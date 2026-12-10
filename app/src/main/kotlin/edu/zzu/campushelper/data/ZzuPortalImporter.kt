package edu.zzu.campushelper.data

import edu.zzu.campushelper.model.CourseItem
import edu.zzu.campushelper.model.GpaCourse
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

enum class PortalImportMode {
  COURSES,
  GRADES,
}

data class CourseExtractionResult(
  val sourceLabel: String,
  val courses: List<CourseItem>,
  val semesterStartDateIso: String = "",
)

@Serializable
private data class RawExtractedCourse(
  val name: String = "",
  val location: String = "",
  val teacher: String = "",
  val dayOfWeek: Int = 1,
  val startPeriod: Int = 1,
  val endPeriod: Int = 2,
  val startWeek: Int = 1,
  val endWeek: Int = 18,
  val weekParity: Int = 0,
  val weeksLabel: String = "",
  val credit: Double = 3.0,
)

@Serializable
private data class RawCoursePayload(
  val source: String = "",
  val semesterStartDate: String = "",
  val items: List<RawExtractedCourse> = emptyList(),
)

@Serializable
private data class RawExtractedGrade(
  val name: String = "",
  val credit: Double = 2.0,
  val score: Int = 85,
)

object ZzuPortalImporter {
  const val URL_ZZU_STUDENT = "https://jwxt.zzu.edu.cn/student/home"
  const val URL_ZZU_SECONDARY_PORTAL = "https://jwxt.zzu.edu.cn/manager/secondary-portal"
  const val URL_ZZU_EHALL = "https://ehall.v.zzu.edu.cn/"
  const val URL_ZZU_OLD_JW = "https://jw.v.zzu.edu.cn/eams/login.action"

  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  /**
   * 注入在页面加载期的被动嗅探脚本（含动态 iframe 监听）：
   * 拦截新版树维学生端课表接口 JSON 响应。
   */
  val NETWORK_SNIFFER_JS: String = """
    (function() {
      function installOn(win) {
        try {
          if (!win || win.__ZZU_SNIFFER_INSTALLED__) return;
          win.__ZZU_SNIFFER_INSTALLED__ = true;
          var root = win.top || win;
          if (!root.__ZZU_CAPTURED_COURSE_PAYLOADS__) root.__ZZU_CAPTURED_COURSE_PAYLOADS__ = [];

          function maybeSave(url, text) {
            if (!text || typeof text !== 'string' || text.length < 30) return;
            var looksLikeCourse = text.indexOf('studentTableVms') !== -1 ||
              (text.indexOf('"activities"') !== -1 && (text.indexOf('"weekday"') !== -1 || text.indexOf('"startUnit"') !== -1)) ||
              (url && (url.indexOf('course-table/get-data') !== -1 || url.indexOf('schedule-table/datum') !== -1 || url.indexOf('print-data') !== -1));
            if (looksLikeCourse) {
              try {
                var parsed = JSON.parse(text);
                root.__ZZU_CAPTURED_COURSE_PAYLOADS__.push({ url: String(url || ''), data: parsed });
                if (root.__ZZU_CAPTURED_COURSE_PAYLOADS__.length > 8) {
                  root.__ZZU_CAPTURED_COURSE_PAYLOADS__.shift();
                }
              } catch (e) {}
            }
          }

          if (win.XMLHttpRequest && win.XMLHttpRequest.prototype) {
            var origOpen = win.XMLHttpRequest.prototype.open;
            var origSend = win.XMLHttpRequest.prototype.send;
            win.XMLHttpRequest.prototype.open = function(method, url) {
              this.__zzu_url = url;
              return origOpen.apply(this, arguments);
            };
            win.XMLHttpRequest.prototype.send = function() {
              this.addEventListener('load', function() {
                try {
                  if (this.status >= 200 && this.status < 300 && typeof this.responseText === 'string') {
                    maybeSave(this.__zzu_url, this.responseText);
                  }
                } catch (e) {}
              });
              return origSend.apply(this, arguments);
            };
          }

          if (typeof win.fetch === 'function') {
            var origFetch = win.fetch;
            win.fetch = function(input, init) {
              var reqUrl = typeof input === 'string' ? input : (input && input.url ? input.url : '');
              return origFetch.apply(this, arguments).then(function(resp) {
                try {
                  resp.clone().text().then(function(txt) { maybeSave(reqUrl, txt); }).catch(function(){});
                } catch (e) {}
                return resp;
              });
            };
          }

          // Watch dynamically inserted iframes (jwxt loads "我的课表" inside dynamic iframes)
          if (win.MutationObserver && win.document && win.document.documentElement) {
            var mo = new win.MutationObserver(function() {
              try {
                var fs = win.frames || [];
                for (var j = 0; j < fs.length; j++) installOn(fs[j]);
              } catch (e) {}
            });
            mo.observe(win.document.documentElement, { childList: true, subtree: true });
          }

          var frames = win.frames || [];
          for (var i = 0; i < frames.length; i++) {
            installOn(frames[i]);
          }
        } catch (e) {}
      }
      installOn(window);
    })();
  """.trimIndent()

  /**
   * 针对郑州大学新版本科教育教学服务平台（jwxt.zzu.edu.cn/student/）定制的高精度提取脚本：
   * 1. 优先使用拦截到的官方 JSON（studentTableVms / activities）
   * 2. 次选针对郑大课表单元格精确格式（如 `(2~16(双)周)(5-6节)主校区 南1-301 张明`、`#1(2周)(1-4节) & 0、物理实验基本知识`）
   *    的二维 rowspan/colspan 占位矩阵 + 时间锚点切分解析器，杜绝周次误识别、教室教师粘连与班级人数污染
   * 3. 自动抓取页面上的 `学期起始日期：YYYY-MM-DD`
   */
  val COURSE_EXTRACT_JS: String = """
    (function() {
      function collectFrames(win, docs, wins) {
        try {
          if (!win || !win.document) return;
          docs.push(win.document);
          wins.push(win);
          var frames = win.frames || [];
          for (var i = 0; i < frames.length; i++) {
            collectFrames(frames[i], docs, wins);
          }
        } catch (e) {}
      }

      function findSemesterStartDate(docs) {
        for (var i = 0; i < docs.length; i++) {
          var txt = (docs[i].body && docs[i].body.innerText) ? docs[i].body.innerText : '';
          var m = txt.match(/学期起始日期[:：]?\s*(\d{4}-\d{2}-\d{2})/);
          if (m) return m[1];
        }
        return '';
      }

      function parseWeeksExpr(expr) {
        var clean = String(expr || '').replace(/\s+/g, '').trim();
        var parity = 0;
        if (clean.indexOf('单') !== -1) parity = 1;
        else if (clean.indexOf('双') !== -1) parity = 2;
        var nums = (clean.match(/\d{1,2}/g) || []).map(Number).filter(function(n){ return n >= 1 && n <= 24; });
        var sw = nums.length ? Math.min.apply(null, nums) : 1;
        var ew = nums.length ? Math.max.apply(null, nums) : 18;
        return { startWeek: sw, endWeek: ew, weekParity: parity, weeksLabel: clean };
      }

      function extractName(v) {
        if (!v) return '';
        if (typeof v === 'string') return v.trim();
        if (typeof v === 'object') return String(v.nameZh || v.name || v.title || v.roomName || '').trim();
        return '';
      }

      function extractTeachers(a) {
        if (Array.isArray(a.teachers)) return a.teachers.map(extractName).filter(Boolean).join(',');
        if (Array.isArray(a.teacherNames)) return a.teacherNames.filter(Boolean).join(',');
        return extractName(a.teacher || a.teacherName);
      }

      function normalizeActivities(acts) {
        var out = [];
        if (!Array.isArray(acts)) return out;
        for (var i = 0; i < acts.length; i++) {
          var a = acts[i];
          if (!a || typeof a !== 'object') continue;
          var name = extractName(a.courseName || a.course || a.lessonName || a.name).trim();
          if (!name) continue;
          var weekday = parseInt(a.weekday || a.dayOfWeek || a.weekDay || 0, 10);
          if (!(weekday >= 1 && weekday <= 7)) continue;
          var startP = parseInt(a.startUnit || a.startSection || a.startPeriod || 0, 10);
          var endP = parseInt(a.endUnit || a.endSection || a.endPeriod || startP, 10);
          if (!(startP >= 1 && startP <= 12)) continue;
          startP = Math.min(10, startP);
          endP = Math.min(10, Math.max(startP, endP));

          var wIdx = Array.isArray(a.weekIndexes) ? a.weekIndexes.map(Number).filter(function(n){ return n >= 1 && n <= 25; }) : [];
          var wMeta = parseWeeksExpr(a.weeksStr || a.weekStr || '');
          var sw = wIdx.length ? Math.min.apply(null, wIdx) : wMeta.startWeek;
          var ew = wIdx.length ? Math.max.apply(null, wIdx) : wMeta.endWeek;
          var parity = wMeta.weekParity;
          if (parity === 0 && wIdx.length >= 3) {
            var allOdd = wIdx.every(function(n){ return n % 2 === 1; });
            var allEven = wIdx.every(function(n){ return n % 2 === 0; });
            if (allOdd) parity = 1;
            else if (allEven) parity = 2;
          }

          var room = extractName(a.room || a.roomName || a.classroom || a.place) || '主校区教学楼';
          var building = extractName(a.building || a.campus);
          if (building && room.indexOf(building) === -1 && room !== '主校区教学楼') {
            room = building + ' ' + room;
          }
          var credit = parseFloat(a.credits || a.credit || (a.course && a.course.credits) || 3.0) || 3.0;

          out.push({
            name: name,
            location: room,
            teacher: extractTeachers(a),
            dayOfWeek: weekday,
            startPeriod: startP,
            endPeriod: endP,
            startWeek: sw,
            endWeek: ew,
            weekParity: parity,
            weeksLabel: wMeta.weeksLabel || (sw === ew ? (sw + '周') : (sw + '-' + ew + '周')),
            credit: credit
          });
        }
        return out;
      }

      function extractFromAnyJsonObject(obj) {
        if (!obj || typeof obj !== 'object') return [];
        var out = [];
        if (Array.isArray(obj.studentTableVms)) {
          for (var i = 0; i < obj.studentTableVms.length; i++) {
            out = out.concat(normalizeActivities(obj.studentTableVms[i] && obj.studentTableVms[i].activities));
          }
        }
        if (obj.studentTableVm && obj.studentTableVm.activities) {
          out = out.concat(normalizeActivities(obj.studentTableVm.activities));
        }
        if (Array.isArray(obj.activities)) {
          out = out.concat(normalizeActivities(obj.activities));
        }
        if (obj.result && typeof obj.result === 'object') out = out.concat(extractFromAnyJsonObject(obj.result));
        if (obj.data && typeof obj.data === 'object') out = out.concat(extractFromAnyJsonObject(obj.data));
        return out;
      }

      function weekdayFromHeaderText(text) {
        var t = (text || '').replace(/\s+/g, '');
        if (t.indexOf('星期一') !== -1 || t.indexOf('周一') !== -1) return 1;
        if (t.indexOf('星期二') !== -1 || t.indexOf('周二') !== -1) return 2;
        if (t.indexOf('星期三') !== -1 || t.indexOf('周三') !== -1) return 3;
        if (t.indexOf('星期四') !== -1 || t.indexOf('周四') !== -1) return 4;
        if (t.indexOf('星期五') !== -1 || t.indexOf('周五') !== -1) return 5;
        if (t.indexOf('星期六') !== -1 || t.indexOf('周六') !== -1) return 6;
        if (t.indexOf('星期日') !== -1 || t.indexOf('星期天') !== -1 || t.indexOf('周日') !== -1 || t.indexOf('周天') !== -1) return 7;
        return 0;
      }

      function splitZzuTail(rawTail) {
        var tail = (rawTail || '')
          .replace(/人数\s*[:：]\s*\d+\s*\/\s*\d+.*$/g, '')
          .replace(/[\r\n]+/g, ' ')
          .replace(/\s+/g, ' ')
          .trim();
        if (!tail) return { location: '主校区教学楼', teacher: '' };

        // Experiment format: "& 0、物理实验基本知识" or "& 2、示波器的使用(302)"
        if (tail.charAt(0) === '&' || tail.indexOf('& ') === 0) {
          var expLoc = tail.replace(/^&\s*/, '').trim();
          return { location: expLoc || '物理/专业实验室', teacher: '' };
        }

        // Regular format: "主校区 北2-105 王林" or "主校区 南1-301 张明"
        var tokens = tail.split(/\s+/).filter(Boolean);
        var teacher = '';
        if (tokens.length >= 2) {
          var last = tokens[tokens.length - 1];
          if (/^[\u4e00-\u9fa5·]{2,4}$/.test(last) && !/(校区|教学楼|体育馆|操场|实验室|中心|全校)/.test(last)) {
            teacher = last;
            tokens.pop();
          }
        }
        // Remove redundant leading campus prefix if classroom already present
        if (tokens.length >= 2 && /^(主校区|南校区|北校区|东校区)$/.test(tokens[0])) {
          tokens.shift();
        }
        var location = tokens.join(' ').trim() || '主校区教学楼';
        return { location: location, teacher: teacher };
      }

      /**
       * 郑大 jwxt 单元格精准锚点解析：
       * 直接定位每一条 `(周次)(节次)地点 教师` 锚点，向上回溯提取完整课程名（自动拼接被换行折断的 `(Ⅰ)`/`(Ⅱ)`），
       * 彻底忽略班级名单和 `人数:xx/xx` 干扰，完美支持一格多门课及多批次实验课！
       */
      function parseZzuCellText(cellText, day, fallbackStartP, fallbackEndP) {
        var out = [];
        // Normalize soft wraps inside "(1~15(单)周)(1-2节)..." before splitting lines
        var normalized = String(cellText || '')
          .replace(/\r\n/g, '\n')
          .replace(/周\)\s*\n\s*\(/g, '周)(')
          .replace(/-\s*\n\s*(\d+节\))/g, '-$1')
          .replace(/(\d+)\s*-\s*\n\s*(\d+)/g, '$1-$2');

        var lines = normalized.split('\n').map(function(l){ return l.trim(); }).filter(Boolean);
        if (lines.length === 0) return out;

        // Rejoin lines where "(...周)(...节)" got wrapped mid-line before the room/teacher
        var merged = [];
        for (var i = 0; i < lines.length; i++) {
          var line = lines[i];
          if (merged.length > 0 && /^\d+[-~]\d+节\)/.test(line)) {
            merged[merged.length - 1] = merged[merged.length - 1] + line;
          } else if (merged.length > 0 && /^[\(（]?[ⅠⅡⅢⅣI1-4]+[\)）]$/.test(line)) {
            merged[merged.length - 1] = merged[merged.length - 1] + line;
          } else if (merged.length > 0 && /^[）\)]$/.test(line)) {
            merged[merged.length - 1] = merged[merged.length - 1] + line;
          } else if (merged.length > 0 && /[\(（][^\)）]*周\)\s*\(\d{1,2}\s*[-~]\s*\d{1,2}节\)\s*$/.test(merged[merged.length - 1]) && !/人数|级\d*班|学院/.test(line)) {
            merged[merged.length - 1] = merged[merged.length - 1] + ' ' + line;
          } else {
            merged.push(line);
          }
        }

        // Also append continuation room/teacher line right after "(周)(节)主校区 北2-"
        for (var mIdx = 0; mIdx < merged.length - 1; mIdx++) {
          if (/\([^()]*周\)\s*\(\d{1,2}\s*[-~]\s*\d{1,2}节\)/.test(merged[mIdx])) {
            var nextL = merged[mIdx + 1];
            if (nextL && !/\([^()]*周\)\s*\(\d/.test(nextL) && !/^\(?\d{5,}/.test(nextL) && !/(级|学院|人数|专业|班)/.test(nextL) && nextL.length <= 18) {
              merged[mIdx] = merged[mIdx] + ' ' + nextL;
              merged.splice(mIdx + 1, 1);
            }
          }
        }

        var anchorRe = /(?:#\d+\s*)?\(([^()]*?(?:\([^()]*\))?[^()]*周)\)\s*\((\d{1,2})\s*[-~]\s*(\d{1,2})节\)\s*(.*)/;
        var codeRe = /^[\(（]?\d{4,}[-_]\d+[\)）]?$/;

        for (var idx = 0; idx < merged.length; idx++) {
          var am = merged[idx].match(anchorRe);
          if (!am) continue;

          var wMeta = parseWeeksExpr(am[1]);
          var startP = Math.min(10, Math.max(1, parseInt(am[2], 10) || fallbackStartP));
          var endP = Math.min(10, Math.max(startP, parseInt(am[3], 10) || fallbackEndP));
          var tailInfo = splitZzuTail(am[4]);

          // Walk backward 1..3 lines to find the course name (skipping course code like 221002-025)
          var courseName = '';
          for (var b = idx - 1; b >= Math.max(0, idx - 3); b--) {
            var cand = merged[b];
            if (codeRe.test(cand)) continue;
            if (anchorRe.test(cand)) break;
            if (/(人数\s*[:：]|级\d*班|学院|专业|卓越工程师|全校)/.test(cand)) break;
            if (cand.length >= 2) {
              courseName = cand.replace(/^[★※•·\s]+/, '').replace(/\s+\d{5,}.*$/, '').trim();
              break;
            }
          }
          if (!courseName) continue;

          out.push({
            name: courseName,
            location: tailInfo.location,
            teacher: tailInfo.teacher,
            dayOfWeek: day,
            startPeriod: startP,
            endPeriod: endP,
            startWeek: wMeta.startWeek,
            endWeek: wMeta.endWeek,
            weekParity: wMeta.weekParity,
            weeksLabel: wMeta.weeksLabel,
            credit: 3.0
          });
        }
        return out;
      }

      function parseDomTablesWithMatrix(doc) {
        var found = [];
        var tables = doc.querySelectorAll('table');
        for (var t = 0; t < tables.length; t++) {
          var table = tables[t];
          var txt = table.innerText || '';
          if (txt.indexOf('星期一') === -1 && txt.indexOf('周一') === -1) continue;
          var rows = table.querySelectorAll('tr');
          if (rows.length < 2) continue;

          var occupied = [];
          function isOcc(r, c) { return occupied[r] && occupied[r][c]; }
          function markOcc(r, c, rs, cs) {
            for (var dr = 0; dr < rs; dr++) {
              if (!occupied[r + dr]) occupied[r + dr] = {};
              for (var dc = 0; dc < cs; dc++) occupied[r + dr][c + dc] = true;
            }
          }

          var colToWeekday = {};
          var headerRowIdx = -1;

          for (var r = 0; r < rows.length; r++) {
            var cells = rows[r].querySelectorAll('th,td');
            var col = 0;
            var rowWeekdayHits = 0;
            var positioned = [];

            for (var ci = 0; ci < cells.length; ci++) {
              while (isOcc(r, col)) col++;
              var cell = cells[ci];
              var rs = Math.max(1, parseInt(cell.getAttribute('rowspan') || '1', 10) || 1);
              var cs = Math.max(1, parseInt(cell.getAttribute('colspan') || '1', 10) || 1);
              markOcc(r, col, rs, cs);
              var text = (cell.innerText || '').trim();
              positioned.push({ col: col, rs: rs, text: text });

              if (headerRowIdx === -1) {
                var wd = weekdayFromHeaderText(text);
                if (wd > 0) {
                  colToWeekday[col] = wd;
                  rowWeekdayHits++;
                }
              }
              col += cs;
            }

            if (headerRowIdx === -1 && rowWeekdayHits >= 5) {
              headerRowIdx = r;
              continue;
            }
            if (headerRowIdx === -1) continue;

            var startP = Math.min(10, Math.max(1, r - headerRowIdx));
            for (var j = 0; j < positioned.length; j++) {
              var item = positioned[j];
              var wd = colToWeekday[item.col];
              if (!wd || !item.text || item.text.length < 4) continue;
              var endP = Math.min(10, Math.max(startP, startP + item.rs - 1));
              var parsedItems = parseZzuCellText(item.text, wd, startP, endP);
              found = found.concat(parsedItems);
            }
          }
        }
        return found;
      }

      var docs = [], wins = [];
      collectFrames(window, docs, wins);
      var semesterStartDate = findSemesterStartDate(docs);

      // 1. Check passively captured official XHR/Fetch payloads
      try {
        var root = window.top || window;
        var payloads = root.__ZZU_CAPTURED_COURSE_PAYLOADS__ || [];
        for (var p = payloads.length - 1; p >= 0; p--) {
          var extracted = extractFromAnyJsonObject(payloads[p].data);
          if (extracted.length > 0) {
            return JSON.stringify({
              source: '教务官方 JSON 接口（高精度）',
              semesterStartDate: semesterStartDate,
              items: extracted
            });
          }
        }
      } catch (e) {}

      // 2. Check window variables on main page and iframes
      for (var w = 0; w < wins.length; w++) {
        try {
          var fromWin = extractFromAnyJsonObject(wins[w]);
          if (fromWin.length > 0) {
            return JSON.stringify({
              source: '教务页面数据模型（高精度）',
              semesterStartDate: semesterStartDate,
              items: fromWin
            });
          }
        } catch (e) {}
      }

      // 3. ZZU-calibrated 2D occupancy-matrix + exact time-anchor parser
      var domItems = [];
      for (var dm = 0; dm < docs.length; dm++) {
        domItems = domItems.concat(parseDomTablesWithMatrix(docs[dm]));
      }
      return JSON.stringify({
        source: '郑大新版课表精准解析',
        semesterStartDate: semesterStartDate,
        items: domItems
      });
    })();
  """.trimIndent()

  val GRADE_EXTRACT_JS: String = """
    (function() {
      var results = [];
      function collectDocs(win, out) {
        try {
          if (!win || !win.document) return;
          out.push(win.document);
          var frames = win.frames || [];
          for (var i = 0; i < frames.length; i++) collectDocs(frames[i], out);
        } catch (e) {}
      }

      function toNumericScore(raw) {
        var s = (raw || '').trim();
        if (!s) return null;
        var num = parseFloat(s);
        if (!isNaN(num) && num >= 0 && num <= 100) return Math.round(num);
        if (s.indexOf('优') !== -1 || s === 'A' || s === 'A+') return 95;
        if (s.indexOf('良') !== -1 || s === 'B' || s === 'B+') return 85;
        if (s.indexOf('中') !== -1 || s === 'C') return 75;
        if (s.indexOf('及格') !== -1 || s.indexOf('合格') !== -1 || s === 'D') return 65;
        if (s.indexOf('不及格') !== -1 || s.indexOf('不合格') !== -1 || s === 'F') return 50;
        return null;
      }

      var seen = {};
      function extractFromHeaderAndRows(headers, dataRows) {
        var joined = headers.join('|');
        if ((joined.indexOf('课程') === -1 && joined.indexOf('科目') === -1) ||
            (joined.indexOf('学分') === -1 && joined.indexOf('成绩') === -1 && joined.indexOf('最终') === -1)) {
          return;
        }
        var nameIdx = -1, creditIdx = -1, scoreIdx = -1;
        for (var i = 0; i < headers.length; i++) {
          var h = headers[i];
          if (nameIdx === -1 && (h.indexOf('课程名称') !== -1 || h === '课程' || h === '课程名')) nameIdx = i;
          if (creditIdx === -1 && h.indexOf('学分') !== -1) creditIdx = i;
          if (h.indexOf('最终') !== -1 || h === '总评成绩' || h === '成绩' || h === '总评') scoreIdx = i;
        }
        if (nameIdx === -1) return;

        for (var rr = 0; rr < dataRows.length; rr++) {
          var tds = dataRows[rr].querySelectorAll('td');
          if (tds.length <= nameIdx) continue;
          var name = (tds[nameIdx].innerText || '').trim();
          if (!name || name === '总计' || name === '合计') continue;
          var credit = creditIdx >= 0 && tds[creditIdx] ? parseFloat((tds[creditIdx].innerText || '').trim()) : 2.0;
          if (isNaN(credit) || credit <= 0) credit = 2.0;
          var score = scoreIdx >= 0 && tds[scoreIdx] ? toNumericScore(tds[scoreIdx].innerText) : null;
          if (score === null) {
            for (var k = tds.length - 1; k >= 0; k--) {
              if (k === nameIdx || k === creditIdx) continue;
              var tryScore = toNumericScore(tds[k].innerText);
              if (tryScore !== null) { score = tryScore; break; }
            }
          }
          if (score !== null && !seen[name + '_' + credit + '_' + score]) {
            seen[name + '_' + credit + '_' + score] = true;
            results.push({ name: name, credit: credit, score: score });
          }
        }
      }

      var docs = [];
      collectDocs(window, docs);
      for (var d = 0; d < docs.length; d++) {
        var splitTables = docs[d].querySelectorAll('.el-table, .ant-table');
        for (var st = 0; st < splitTables.length; st++) {
          var ths = splitTables[st].querySelectorAll('thead th');
          var hdr = [];
          for (var hi = 0; hi < ths.length; hi++) hdr.push((ths[hi].innerText || '').replace(/\s+/g, '').trim());
          var bodyRows = splitTables[st].querySelectorAll('tbody tr');
          if (hdr.length > 0 && bodyRows.length > 0) extractFromHeaderAndRows(hdr, bodyRows);
        }
        var tables = docs[d].querySelectorAll('table');
        for (var t = 0; t < tables.length; t++) {
          var rows = tables[t].querySelectorAll('tr');
          if (rows.length < 2) continue;
          for (var r = 0; r < Math.min(3, rows.length); r++) {
            var cells = rows[r].querySelectorAll('th,td');
            var texts = [];
            for (var c = 0; c < cells.length; c++) texts.push((cells[c].innerText || '').replace(/\s+/g, '').trim());
            var rest = [];
            for (var rr = r + 1; rr < rows.length; rr++) rest.push(rows[rr]);
            extractFromHeaderAndRows(texts, rest);
          }
        }
      }
      return JSON.stringify(results);
    })();
  """.trimIndent()

  fun parseExtractedCoursesResult(rawResult: String): CourseExtractionResult {
    val unquoted = unquoteJsJson(rawResult)
    if (unquoted.isBlank() || unquoted == "null") {
      return CourseExtractionResult("", emptyList())
    }
    val payload = runCatching {
      json.decodeFromString<RawCoursePayload>(unquoted)
    }.getOrNull()

    val source = payload?.source?.ifBlank { "网页解析" } ?: "网页解析"
    val semesterStart = payload?.semesterStartDate.orEmpty().trim()
    val rawList = payload?.items ?: runCatching {
      json.decodeFromString<List<RawExtractedCourse>>(unquoted)
    }.getOrElse { emptyList() }

    val colorByName = linkedMapOf<String, Int>()
    val items = rawList
      .filter { it.name.isNotBlank() && it.dayOfWeek in 1..7 && it.startPeriod in 1..10 }
      .distinctBy { "${it.name.trim()}|${it.dayOfWeek}|${it.startPeriod}|${it.endPeriod}|${it.startWeek}-${it.endWeek}|${it.location.trim()}" }
      .map { item ->
        val cleanName = item.name.trim()
        val colorIdx = colorByName.getOrPut(cleanName) { colorByName.size % 6 }
        val startP = item.startPeriod.coerceIn(1, 10)
        val endP = item.endPeriod.coerceIn(startP, 10)
        val startW = item.startWeek.coerceIn(1, 20)
        val endW = item.endWeek.coerceIn(startW, 20)
        CourseItem(
          id = UUID.randomUUID().toString(),
          name = cleanName,
          location = item.location.trim().ifEmpty { "主校区教学楼" },
          teacher = item.teacher.trim(),
          dayOfWeek = item.dayOfWeek.coerceIn(1, 7),
          startPeriod = startP,
          endPeriod = endP,
          startWeek = startW,
          endWeek = endW,
          weekParity = item.weekParity.coerceIn(0, 2),
          weeksLabel = item.weeksLabel.trim(),
          credit = item.credit.coerceIn(0.5, 12.0),
          colorIndex = colorIdx,
        )
      }
      .sortedWith(compareBy<CourseItem> { it.dayOfWeek }.thenBy { it.startPeriod }.thenBy { it.startWeek })

    return CourseExtractionResult(
      sourceLabel = source,
      courses = items,
      semesterStartDateIso = semesterStart,
    )
  }

  fun parseExtractedCoursesJson(rawResult: String): List<CourseItem> =
    parseExtractedCoursesResult(rawResult).courses

  fun parseExtractedGradesJson(rawResult: String): List<GpaCourse> {
    val unquoted = unquoteJsJson(rawResult)
    if (unquoted.isBlank() || unquoted == "null") return emptyList()
    val rawList = runCatching {
      json.decodeFromString<List<RawExtractedGrade>>(unquoted)
    }.getOrElse { emptyList() }
    return rawList
      .filter { it.name.isNotBlank() }
      .map { item ->
        GpaCourse(
          id = UUID.randomUUID().toString(),
          name = item.name.trim(),
          credit = item.credit.coerceIn(0.5, 12.0),
          score = item.score.coerceIn(0, 100),
        )
      }
  }

  /**
   * 兜底解析：支持新版树维 JSON、郑大新版课表复制块（`(周次)(节次)主校区 教室 教师`）、
   * 老版 EAMS HTML（TaskActivity）以及常规单行文本/CSV。
   */
  fun parseCoursesFromTextOrHtml(content: String): List<CourseItem> {
    val trimmed = content.trim()
    if (trimmed.contains("studentTableVms") || (trimmed.contains("\"activities\"") && trimmed.contains("\"weekday\""))) {
      val fromJson = parseShuweiJsonText(trimmed)
      if (fromJson.isNotEmpty()) return fromJson
    }
    if (content.contains("TaskActivity(")) {
      val eamsCourses = parseEamsHtmlSource(content)
      if (eamsCourses.isNotEmpty()) return eamsCourses
    }
    // Check if content matches ZZU jwxt multi-line cell blocks (with "(...周)(...节)" anchors)
    val zzuBlocks = parseZzuFormattedBlocks(content)
    if (zzuBlocks.isNotEmpty()) return zzuBlocks

    val dayRegex = Regex("周([一二三四五六日天1-7])|星期([一二三四五六日天1-7])")
    val periodRegex = Regex("第?(\\d{1,2})\\s*[-~至到]\\s*(\\d{1,2})节?")
    val weekRegex = Regex("(\\d{1,2})\\s*[-~]\\s*(\\d{1,2})周")

    val lines = content
      .replace("\r\n", "\n")
      .split("\n")
      .map { it.trim() }
      .filter { it.length >= 4 && !it.startsWith("#") }

    val parsed = mutableListOf<CourseItem>()
    lines.forEachIndexed { idx, line ->
      val dayMatch = dayRegex.find(line) ?: return@forEachIndexed
      val dayChar = (dayMatch.groupValues[1].ifEmpty { dayMatch.groupValues[2] }).firstOrNull() ?: return@forEachIndexed
      val dayOfWeek = chineseDayToInt(dayChar) ?: return@forEachIndexed

      val periodMatch = periodRegex.find(line)
      val startPeriod = periodMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 10) ?: 1
      val endPeriod = periodMatch?.groupValues?.get(2)?.toIntOrNull()?.coerceIn(startPeriod, 10)
        ?: (startPeriod + 1).coerceAtMost(10)

      val weekMatch = weekRegex.find(line)
      val startWeek = weekMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 20) ?: 1
      val endWeek = weekMatch?.groupValues?.get(2)?.toIntOrNull()?.coerceIn(startWeek, 20) ?: 18

      val tokens = line.split(Regex("[\\t,，|]+|\\s{2,}")).map { it.trim() }.filter { it.isNotBlank() }
      val name = tokens.firstOrNull { token ->
        !dayRegex.containsMatchIn(token) && !periodRegex.matches(token)
      } ?: line.substringBefore(dayMatch.value).trim()

      if (name.isBlank()) return@forEachIndexed

      val location = tokens.firstOrNull { token ->
        token != name && (
          token.contains("楼") || token.contains("教") || token.contains("馆") ||
            token.contains("室") || token.contains("中心") || Regex("\\d+-\\d+").containsMatchIn(token)
          )
      } ?: tokens.getOrNull(3) ?: "主校区教学楼"

      val credit = tokens.lastOrNull()?.toDoubleOrNull()?.takeIf { it in 0.5..12.0 } ?: 3.0
      val teacher = tokens.firstOrNull { token ->
        token != name && token != location && !dayRegex.containsMatchIn(token) &&
          !periodRegex.containsMatchIn(token) && !weekRegex.containsMatchIn(token) &&
          token.toDoubleOrNull() == null && token.length <= 6
      } ?: ""

      parsed += CourseItem(
        id = UUID.randomUUID().toString(),
        name = name,
        location = location,
        teacher = teacher,
        dayOfWeek = dayOfWeek,
        startPeriod = startPeriod,
        endPeriod = endPeriod,
        startWeek = startWeek,
        endWeek = endWeek,
        credit = credit,
        colorIndex = idx % 6,
      )
    }
    return parsed
  }

  /**
   * 纯 Kotlin 版的郑大新版教务单元格块解析器（同时供单元测试验证和文本粘贴导入复用）。
   */
  fun parseZzuFormattedBlocks(content: String, defaultDayOfWeek: Int = 1): List<CourseItem> {
    val anchorRegex = Regex("""(?:#\d+\s*)?\(([^()]*?(?:\([^()]*\))?[^()]*周)\)\s*\((\d{1,2})\s*[-~]\s*(\d{1,2})节\)\s*(.*)""")
    val codeRegex = Regex("""^[\(（]?\d{4,}[-_]\d+[\)）]?$""")
    val dayHeaderRegex = Regex("""^(?:星期|周)([一二三四五六日天1-7])$""")

    val rawLines = content.replace("\r\n", "\n").split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    val merged = mutableListOf<String>()
    for (line in rawLines) {
      if (merged.isNotEmpty() && Regex("""^[\(（]?[ⅠⅡⅢⅣI1-4]+[\)）]$""").matches(line)) {
        merged[merged.lastIndex] = merged.last() + line
      } else if (merged.isNotEmpty() && (line == ")" || line == "）")) {
        merged[merged.lastIndex] = merged.last() + line
      } else {
        merged.add(line)
      }
    }

    var currentDay = defaultDayOfWeek.coerceIn(1, 7)
    val colorByName = linkedMapOf<String, Int>()
    val out = mutableListOf<CourseItem>()

    for (idx in merged.indices) {
      val dayHeader = dayHeaderRegex.find(merged[idx])
      if (dayHeader != null) {
        chineseDayToInt(dayHeader.groupValues[1].first())?.let { currentDay = it }
        continue
      }

      val am = anchorRegex.find(merged[idx]) ?: continue
      val weeksRaw = am.groupValues[1].replace(" ", "")
      val parity = when {
        weeksRaw.contains("单") -> 1
        weeksRaw.contains("双") -> 2
        else -> 0
      }
      val weekNums = Regex("""\d{1,2}""").findAll(weeksRaw).mapNotNull { it.value.toIntOrNull() }.filter { it in 1..24 }.toList()
      val startW = weekNums.minOrNull() ?: 1
      val endW = (weekNums.maxOrNull() ?: 18).coerceAtMost(20)

      val startP = (am.groupValues[2].toIntOrNull() ?: 1).coerceIn(1, 10)
      val endP = (am.groupValues[3].toIntOrNull() ?: startP).coerceIn(startP, 10)

      val rawTail = am.groupValues[4]
        .replace(Regex("""人数\s*[:：]\s*\d+\s*/\s*\d+.*$"""), "")
        .trim()
      val (location, teacher) = if (rawTail.startsWith("&")) {
        rawTail.removePrefix("&").trim().ifBlank { "专业实验室" } to ""
      } else {
        val tokens = rawTail.split(Regex("\\s+")).filter { it.isNotBlank() }.toMutableList()
        var tName = ""
        if (tokens.size >= 2) {
          val last = tokens.last()
          if (Regex("""^[\u4e00-\u9fa5·]{2,4}$""").matches(last) &&
            !Regex("""(校区|教学楼|体育馆|操场|实验室|中心|全校)""").containsMatchIn(last)
          ) {
            tName = last
            tokens.removeAt(tokens.lastIndex)
          }
        }
        if (tokens.size >= 2 && Regex("""^(主校区|南校区|北校区|东校区)$""").matches(tokens.first())) {
          tokens.removeAt(0)
        }
        (tokens.joinToString(" ").ifBlank { "主校区教学楼" }) to tName
      }

      var courseName = ""
      for (b in (idx - 1) downTo maxOf(0, idx - 3)) {
        val cand = merged[b]
        if (codeRegex.matches(cand)) continue
        if (anchorRegex.containsMatchIn(cand) || dayHeaderRegex.matches(cand)) break
        if (Regex("""(人数\s*[:：]|级\d*班|学院|专业|卓越工程师|全校)""").containsMatchIn(cand)) break
        if (cand.length >= 2) {
          courseName = cand.replace(Regex("""^[★※•·\s]+"""), "").trim()
          break
        }
      }
      if (courseName.isBlank()) continue

      val colorIdx = colorByName.getOrPut(courseName) { colorByName.size % 6 }
      out += CourseItem(
        id = UUID.randomUUID().toString(),
        name = courseName,
        location = location,
        teacher = teacher,
        dayOfWeek = currentDay,
        startPeriod = startP,
        endPeriod = endP,
        startWeek = startW,
        endWeek = endW,
        weekParity = parity,
        weeksLabel = weeksRaw,
        credit = 3.0,
        colorIndex = colorIdx,
      )
    }
    return out
  }

  private fun parseShuweiJsonText(raw: String): List<CourseItem> {
    val jsonStart = raw.indexOf('{')
    val jsonEnd = raw.lastIndexOf('}')
    if (jsonStart < 0 || jsonEnd <= jsonStart) return emptyList()
    val rootEl = runCatching { json.parseToJsonElement(raw.substring(jsonStart, jsonEnd + 1)) }.getOrNull() ?: return emptyList()
    val activities = mutableListOf<JsonObject>()
    collectActivityObjects(rootEl, activities)
    if (activities.isEmpty()) return emptyList()

    val colorByName = linkedMapOf<String, Int>()
    return activities.mapNotNull { obj ->
      val name = extractJsonName(obj["courseName"] ?: obj["course"] ?: obj["lessonName"])
        .replace(Regex("""[\(（][^\)）]{1,18}[\)）]$"""), "")
        .trim()
      if (name.isBlank()) return@mapNotNull null

      val weekday = obj["weekday"]?.jsonPrimitive?.intOrNull
        ?: obj["dayOfWeek"]?.jsonPrimitive?.intOrNull
        ?: return@mapNotNull null
      if (weekday !in 1..7) return@mapNotNull null

      val startUnit = obj["startUnit"]?.jsonPrimitive?.intOrNull
        ?: obj["startPeriod"]?.jsonPrimitive?.intOrNull
        ?: return@mapNotNull null
      val endUnit = obj["endUnit"]?.jsonPrimitive?.intOrNull
        ?: obj["endPeriod"]?.jsonPrimitive?.intOrNull
        ?: startUnit

      val weekIndexes = (obj["weekIndexes"] as? JsonArray)
        ?.mapNotNull { it.jsonPrimitive.intOrNull }
        ?.filter { it in 1..25 }
        .orEmpty()
      val startW = weekIndexes.minOrNull() ?: 1
      val endW = weekIndexes.maxOrNull()?.coerceAtMost(20) ?: 18

      val room = extractJsonName(obj["room"] ?: obj["roomName"]).ifBlank { "主校区教学楼" }
      val teachers = (obj["teachers"] as? JsonArray)
        ?.map { extractJsonName(it) }
        ?.filter { it.isNotBlank() }
        ?.joinToString(",")
        ?: extractJsonName(obj["teacherName"])
      val credit = obj["credits"]?.jsonPrimitive?.doubleOrNull
        ?: obj["credit"]?.jsonPrimitive?.doubleOrNull
        ?: 3.0
      val colorIdx = colorByName.getOrPut(name) { colorByName.size % 6 }

      CourseItem(
        id = UUID.randomUUID().toString(),
        name = name,
        location = room,
        teacher = teachers,
        dayOfWeek = weekday,
        startPeriod = startUnit.coerceIn(1, 10),
        endPeriod = endUnit.coerceIn(startUnit.coerceIn(1, 10), 10),
        startWeek = startW.coerceIn(1, 20),
        endWeek = endW.coerceIn(startW.coerceIn(1, 20), 20),
        credit = credit.coerceIn(0.5, 12.0),
        colorIndex = colorIdx,
      )
    }.distinctBy { "${it.name}|${it.dayOfWeek}|${it.startPeriod}|${it.endPeriod}|${it.startWeek}-${it.endWeek}" }
  }

  private fun collectActivityObjects(el: JsonElement, out: MutableList<JsonObject>) {
    when (el) {
      is JsonObject -> {
        val acts = el["activities"] as? JsonArray
        if (acts != null) acts.forEach { if (it is JsonObject) out.add(it) }
        el.values.forEach { child ->
          if (child is JsonObject || child is JsonArray) collectActivityObjects(child, out)
        }
      }
      is JsonArray -> el.forEach { collectActivityObjects(it, out) }
      else -> Unit
    }
  }

  private fun extractJsonName(el: JsonElement?): String = when (el) {
    is JsonPrimitive -> el.contentOrNull?.trim().orEmpty()
    is JsonObject -> (el["nameZh"] ?: el["name"] ?: el["roomName"])?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
    else -> ""
  }

  fun parseGradesFromTextOrHtml(content: String): List<GpaCourse> {
    val cleaned = if (content.contains("<tr", ignoreCase = true)) {
      stripHtmlTableToLines(content)
    } else {
      content
    }
    val lines = cleaned.replace("\r\n", "\n").split("\n").map { it.trim() }.filter { it.isNotBlank() }
    val out = mutableListOf<GpaCourse>()

    for (line in lines) {
      if (line.contains("课程名称") && line.contains("学分")) continue
      val tokens = line.split(Regex("[\\t,，|]+|\\s{2,}")).map { it.trim() }.filter { it.isNotBlank() }
        .ifEmpty { line.split(Regex("\\s+")).filter { it.isNotBlank() } }
      if (tokens.size < 2) continue

      val name = tokens.firstOrNull { token ->
        token.any { it in '\u4e00'..'\u9fff' } &&
          !listOf("必修", "选修", "公选", "任选", "限选", "考查", "考试", "正常", "初修", "重修", "优秀", "良好", "中等", "及格", "不及格").contains(token) &&
          !token.endsWith("学期")
      } ?: tokens.firstOrNull { it.any(Char::isLetter) && it.length >= 2 } ?: continue

      val afterName = tokens.dropWhile { it != name }.drop(1)
      val searchPool = if (afterName.isNotEmpty()) afterName else tokens.filterNot { it == name }

      var credit: Double? = null
      var score: Int? = null

      for (tok in searchPool) {
        val gradeWordScore = textGradeToScore(tok)
        if (gradeWordScore != null && score == null) {
          score = gradeWordScore
          continue
        }
        val num = tok.toDoubleOrNull() ?: continue
        if (credit == null && num in 0.5..12.0) {
          credit = num
        } else if (score == null && num in 30.0..100.0) {
          score = num.toInt()
        }
      }

      if (score != null) {
        out += GpaCourse(
          id = UUID.randomUUID().toString(),
          name = name,
          credit = (credit ?: 2.0).coerceIn(0.5, 12.0),
          score = score.coerceIn(0, 100),
        )
      }
    }
    return out.distinctBy { "${it.name}|${it.credit}|${it.score}" }
  }

  private fun parseEamsHtmlSource(html: String): List<CourseItem> {
    val activityRegex = Regex("""new\s+TaskActivity\((.*)\)""")
    val indexRegex = Regex("""(\d+)\s*\*\s*unitCount\s*\+\s*(\d+)""")
    val quoteRegex = Regex("""["']([^"']*)["']""")
    val lines = html.split("\n", ";")

    data class Acc(
      val name: String,
      val location: String,
      val teacher: String,
      val day: Int,
      var startP: Int,
      var endP: Int,
      val startW: Int,
      val endW: Int,
    )

    var curName = ""
    var curLoc = ""
    var curTeacher = ""
    var curStartW = 1
    var curEndW = 18
    val map = linkedMapOf<String, Acc>()

    for (rawLine in lines) {
      val line = rawLine.trim()
      val act = activityRegex.find(line)
      if (act != null) {
        val args = quoteRegex.findAll(act.groupValues[1]).map { it.groupValues[1].trim() }.toList()
        curTeacher = args.getOrNull(1).orEmpty()
        curName = args.getOrNull(3).orEmpty().replace(Regex("""\([^)]*\)$"""), "").trim()
        curLoc = args.getOrNull(5).orEmpty().ifBlank { "主校区教学楼" }
        val bits = args.getOrNull(6).orEmpty()
        val firstOne = bits.indexOf('1')
        val lastOne = bits.lastIndexOf('1')
        curStartW = if (firstOne > 0) firstOne else 1
        curEndW = if (lastOne > 0) lastOne.coerceAtMost(20) else 18
      } else if (curName.isNotBlank() && line.contains("unitCount")) {
        val idxM = indexRegex.find(line) ?: continue
        val day = (idxM.groupValues[1].toIntOrNull() ?: 0) + 1
        val period = (idxM.groupValues[2].toIntOrNull() ?: 0) + 1
        val key = "$curName|$curLoc|$day|$curStartW-$curEndW"
        val existing = map[key]
        if (existing == null) {
          map[key] = Acc(curName, curLoc, curTeacher, day, period, period, curStartW, curEndW)
        } else {
          if (period < existing.startP) existing.startP = period
          if (period > existing.endP) existing.endP = period
        }
      }
    }

    return map.values.mapIndexed { idx, a ->
      CourseItem(
        id = UUID.randomUUID().toString(),
        name = a.name,
        location = a.location,
        teacher = a.teacher,
        dayOfWeek = a.day.coerceIn(1, 7),
        startPeriod = a.startP.coerceIn(1, 10),
        endPeriod = a.endP.coerceIn(a.startP.coerceIn(1, 10), 10),
        startWeek = a.startW.coerceIn(1, 20),
        endWeek = a.endW.coerceIn(a.startW.coerceIn(1, 20), 20),
        credit = 3.0,
        colorIndex = idx % 6,
      )
    }
  }

  private fun stripHtmlTableToLines(html: String): String {
    return html
      .replace(Regex("</(td|th)>", RegexOption.IGNORE_CASE), "\t")
      .replace(Regex("</tr>", RegexOption.IGNORE_CASE), "\n")
      .replace(Regex("<[^>]+>"), " ")
      .replace("&nbsp;", " ")
  }

  private fun textGradeToScore(text: String): Int? = when {
    text.contains("优秀") || text.equals("A", true) || text.equals("A+", true) -> 95
    text.contains("良好") || text.equals("B", true) || text.equals("B+", true) -> 85
    text.contains("中等") || text.equals("C", true) -> 75
    text.contains("不及格") || text.equals("不合格") || text.equals("F", true) -> 50
    text.contains("及格") || text.contains("合格") || text.equals("D", true) -> 65
    else -> null
  }

  private fun chineseDayToInt(c: Char): Int? = when (c) {
    '一', '1' -> 1
    '二', '2' -> 2
    '三', '3' -> 3
    '四', '4' -> 4
    '五', '5' -> 5
    '六', '6' -> 6
    '日', '天', '7' -> 7
    else -> null
  }

  private fun unquoteJsJson(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
      return runCatching { json.decodeFromString<String>(trimmed) }.getOrElse { trimmed }
    }
    return trimmed
  }
}

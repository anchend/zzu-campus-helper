package edu.zzu.campushelper.data

import edu.zzu.campushelper.model.CourseItem
import edu.zzu.campushelper.model.ExamItem
import edu.zzu.campushelper.model.GpaCourse
import edu.zzu.campushelper.model.ZzuScheduleMeta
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
import java.time.LocalDate
import java.util.UUID

enum class PortalImportMode {
  COURSES,
  GRADES,
  EXAMS,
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
  val activeWeeks: List<Int> = emptyList(),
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
  val countInGpa: Boolean = true,
  val officialGradePoint: Double? = null,
  val semester: String = "",
)

@Serializable
private data class RawExtractedExam(
  val courseName: String = "",
  val dateIso: String = "",
  val startTime: String = "",
  val endTime: String = "",
  val location: String = "",
  val seatNumber: String = "",
  val note: String = "",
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
          if (!win) return;
          var root = win;
          try { if (win.top && win.top.document) root = win.top; } catch (e) {}
          if (!root.__ZZU_CAPTURED_COURSE_PAYLOADS__) root.__ZZU_CAPTURED_COURSE_PAYLOADS__ = [];

          function maybeSave(url, text) {
            if (!text || typeof text !== 'string' || text.length < 30) return;
            var looksLikeCourse = text.indexOf('studentTableVms') !== -1 ||
              text.indexOf('courseTableVms') !== -1 ||
              (text.indexOf('"scheduleList"') !== -1 && text.indexOf('"lessonList"') !== -1) ||
              (text.indexOf('"activities"') !== -1 && (text.indexOf('"weekday"') !== -1 || text.indexOf('"startUnit"') !== -1 || text.indexOf('"startTime"') !== -1)) ||
              (url && (url.indexOf('course-table/get-data') !== -1 || url.indexOf('schedule-table/datum') !== -1 || url.indexOf('schedule-table/get-data') !== -1 || url.indexOf('print-data') !== -1));
            if (looksLikeCourse) {
              try {
                var parsed = JSON.parse(text);
                root.__ZZU_CAPTURED_COURSE_PAYLOADS__.push({ url: String(url || ''), data: parsed });
                if (root.__ZZU_CAPTURED_COURSE_PAYLOADS__.length > 16) {
                  root.__ZZU_CAPTURED_COURSE_PAYLOADS__.shift();
                }
              } catch (e) {}
            }
          }

          function maybeSaveObj(url, obj) {
            if (!obj || typeof obj !== 'object') return;
            try {
              var hasKey = !!(obj.studentTableVms || obj.courseTableVms || obj.activities ||
                (obj.result && (obj.result.scheduleList || obj.result.studentTableVms || obj.result.activities)) ||
                (obj.data && (obj.data.scheduleList || obj.data.studentTableVms || obj.data.activities)));
              var urlHit = url && (url.indexOf('course-table/get-data') !== -1 || url.indexOf('schedule-table/datum') !== -1 || url.indexOf('schedule-table/get-data') !== -1 || url.indexOf('print-data') !== -1);
              if (hasKey || urlHit) {
                root.__ZZU_CAPTURED_COURSE_PAYLOADS__.push({ url: String(url || ''), data: obj });
                if (root.__ZZU_CAPTURED_COURSE_PAYLOADS__.length > 16) {
                  root.__ZZU_CAPTURED_COURSE_PAYLOADS__.shift();
                }
              }
            } catch (e) {}
          }

          if (!win.__ZZU_XHR_HOOKED__) {
            win.__ZZU_XHR_HOOKED__ = true;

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
                    if (this.status >= 200 && this.status < 300) {
                      var rt = this.responseType;
                      if (!rt || rt === 'text') {
                        if (typeof this.responseText === 'string') maybeSave(this.__zzu_url, this.responseText);
                      } else if (rt === 'json' && this.response) {
                        maybeSaveObj(this.__zzu_url, this.response);
                      }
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
                    if (resp && resp.ok && resp.type !== 'opaque') {
                      var ct = (resp.headers && resp.headers.get) ? String(resp.headers.get('content-type') || '') : '';
                      if (ct.indexOf('json') !== -1 || ct.indexOf('text/plain') !== -1 ||
                          (reqUrl && (reqUrl.indexOf('course-table') !== -1 || reqUrl.indexOf('schedule-table') !== -1))) {
                        resp.clone().text().then(function(txt) { maybeSave(reqUrl, txt); }).catch(function(){});
                      }
                    }
                  } catch (e) {}
                  return resp;
                });
              };
            }
          }

          function hookIframes(doc) {
            if (!doc || !doc.querySelectorAll) return;
            var iframes = doc.querySelectorAll('iframe');
            for (var k = 0; k < iframes.length; k++) {
              var ifr = iframes[k];
              if (!ifr.__zzu_load_hooked__) {
                ifr.__zzu_load_hooked__ = true;
                ifr.addEventListener('load', function() {
                  try { installOn(this.contentWindow); } catch (e) {}
                });
              }
              try { if (ifr.contentWindow) installOn(ifr.contentWindow); } catch (e) {}
            }
          }

          // Watch dynamically inserted iframes (debounced so Vue SPA boot is never slowed down)
          if (!win.__ZZU_MO_HOOKED__ && win.MutationObserver && win.document && win.document.documentElement) {
            win.__ZZU_MO_HOOKED__ = true;
            var timer = null;
            var mo = new win.MutationObserver(function(mutations) {
              var hasAdd = false;
              for (var mi = 0; mi < mutations.length; mi++) {
                if (mutations[mi].addedNodes && mutations[mi].addedNodes.length > 0) { hasAdd = true; break; }
              }
              if (!hasAdd || timer) return;
              timer = win.setTimeout(function() {
                timer = null;
                try {
                  hookIframes(win.document);
                } catch (e) {}
              }, 250);
            });
            mo.observe(win.document.documentElement, { childList: true, subtree: true });
          }

          hookIframes(win.document);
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
        var raw = String(expr || '').trim();
        var clean = raw
          .replace(/（/g, '(').replace(/）/g, ')')
          .replace(/[～~—–至到]/g, '-')
          .replace(/[，、；;]/g, ',')
          .replace(/第/g, '')
          .replace(/\s+/g, '');
        if (!clean) {
          return { startWeek: 1, endWeek: 18, weekParity: 0, weeksLabel: '', activeWeeks: [] };
        }
        var seen = {};
        var weeks = [];
        var segs = clean.split(',');
        for (var i = 0; i < segs.length; i++) {
          var seg = segs[i].trim();
          if (!seg) continue;
          var segParity = 0;
          if (seg.indexOf('单') !== -1) segParity = 1;
          else if (seg.indexOf('双') !== -1) segParity = 2;
          var stripped = seg.replace(/[单双周()]/g, '');
          var rm = stripped.match(/(\d{1,2})-(\d{1,2})/);
          if (rm) {
            var a = Math.max(1, Math.min(25, parseInt(rm[1], 10)));
            var b = Math.max(1, Math.min(25, parseInt(rm[2], 10)));
            var lo = Math.min(a, b), hi = Math.max(a, b);
            for (var w = lo; w <= hi; w++) {
              if (segParity === 1 && w % 2 !== 1) continue;
              if (segParity === 2 && w % 2 !== 0) continue;
              if (!seen[w]) { seen[w] = true; weeks.push(w); }
            }
          } else {
            var nums = stripped.match(/\d{1,2}/g) || [];
            for (var k = 0; k < nums.length; k++) {
              var n = parseInt(nums[k], 10);
              if (n >= 1 && n <= 25 && !seen[n]) { seen[n] = true; weeks.push(n); }
            }
          }
        }
        weeks.sort(function(x, y) { return x - y; });
        var sw = weeks.length ? weeks[0] : 1;
        var ew = weeks.length ? weeks[weeks.length - 1] : 18;
        var parity = 0;
        if (weeks.length >= 2) {
          var allOdd = weeks.every(function(n){ return n % 2 === 1; });
          var allEven = weeks.every(function(n){ return n % 2 === 0; });
          if (allOdd) parity = 1;
          else if (allEven) parity = 2;
        }
        return { startWeek: sw, endWeek: ew, weekParity: parity, weeksLabel: raw.replace(/\s+/g, ''), activeWeeks: weeks };
      }

      function parseWeeksBitmask(mask) {
        if (typeof mask !== 'string' || !/^[01]{8,}$/.test(mask)) return [];
        var out = [];
        for (var i = 1; i < mask.length && i <= 25; i++) {
          if (mask.charAt(i) === '1') out.push(i);
        }
        return out;
      }

      function formatWeeksLabelFromArray(arr) {
        if (!arr || !arr.length) return '';
        if (arr.length === 1) return arr[0] + '周';
        var allOdd = arr.length >= 3 && arr.every(function(n){ return n % 2 === 1; });
        var step2 = true;
        for (var i = 1; i < arr.length; i++) {
          if (arr[i] - arr[i - 1] !== 2) { step2 = false; break; }
        }
        if (allOdd && step2) return arr[0] + '-' + arr[arr.length - 1] + '(单)周';
        var allEven = arr.length >= 3 && arr.every(function(n){ return n % 2 === 0; });
        if (allEven && step2) return arr[0] + '-' + arr[arr.length - 1] + '(双)周';
        var parts = [], rs = arr[0], prev = arr[0];
        for (var j = 1; j < arr.length; j++) {
          if (arr[j] === prev + 1) { prev = arr[j]; }
          else { parts.push(rs === prev ? String(rs) : (rs + '-' + prev)); rs = prev = arr[j]; }
        }
        parts.push(rs === prev ? String(rs) : (rs + '-' + prev));
        return parts.join(',') + '周';
      }

      function timeToPeriod(val, isEnd) {
        if (val === null || val === undefined || val === '') return 0;
        var hhmm = 0;
        if (typeof val === 'number') {
          hhmm = val;
        } else {
          var s = String(val).replace(':', '').trim();
          hhmm = parseInt(s, 10) || 0;
        }
        if (hhmm < 700) return 0;
        var starts = [800, 900, 1010, 1110, 1400, 1500, 1610, 1710, 1900, 2000];
        var ends   = [850, 950, 1100, 1200, 1450, 1550, 1700, 1800, 1950, 2050];
        var ref = isEnd ? ends : starts;
        var best = 1, bestDiff = 9999;
        for (var i = 0; i < ref.length; i++) {
          var d = Math.abs(hhmm - ref[i]);
          if (d < bestDiff) { bestDiff = d; best = i + 1; }
        }
        return bestDiff <= 45 ? best : 0;
      }

      function extractName(v) {
        if (!v) return '';
        if (typeof v === 'string') return v.trim();
        if (typeof v === 'object') return String(v.nameZh || v.name || v.title || v.roomName || v.text || '').trim();
        return '';
      }

      function extractTeachers(a) {
        if (Array.isArray(a.teachers)) return a.teachers.map(extractName).filter(Boolean).join(',');
        if (Array.isArray(a.teacherNames)) return a.teacherNames.filter(Boolean).join(',');
        if (Array.isArray(a.teacherAssignmentList)) {
          return a.teacherAssignmentList.map(function(t){ return extractName(t && (t.person || t.teacher || t)); }).filter(Boolean).join(',');
        }
        return extractName(a.teacher || a.teacherName || a.personName);
      }

      function extractWeekIndexes(a) {
        var raw = a.weekIndexes;
        var list = [];
        if (Array.isArray(raw)) {
          list = raw.map(Number);
        } else if (typeof raw === 'string' && raw.trim()) {
          list = (raw.match(/\d{1,2}/g) || []).map(Number);
        } else if (a.weekIndex !== undefined && a.weekIndex !== null) {
          var single = parseInt(a.weekIndex, 10);
          if (!isNaN(single)) list = [single];
        }
        var seen = {}, clean = [];
        for (var i = 0; i < list.length; i++) {
          var n = list[i];
          if (n >= 1 && n <= 25 && !seen[n]) { seen[n] = true; clean.push(n); }
        }
        clean.sort(function(x, y){ return x - y; });
        return clean;
      }

      function normalizeActivities(acts) {
        var out = [];
        if (!Array.isArray(acts)) return out;
        for (var i = 0; i < acts.length; i++) {
          var a = acts[i];
          if (!a || typeof a !== 'object') continue;
          var name = extractName(a.courseName || a.course || a.lessonName || a.name).trim();
          var expName = extractName(a.experiment || a.itemName || a.experimentName);
          if (!name && expName) name = expName;
          if (!name) continue;
          var weekday = parseInt(a.weekday || a.dayOfWeek || a.weekDay || 0, 10);
          if (!(weekday >= 1 && weekday <= 7)) continue;

          var startP = parseInt(a.startUnit || a.startSection || a.startPeriod || a.beginUnit || 0, 10);
          var endP = parseInt(a.endUnit || a.endSection || a.endPeriod || 0, 10);
          if (!(startP >= 1 && startP <= 12)) {
            var unitArr = Array.isArray(a.units) ? a.units : (Array.isArray(a.sections) ? a.sections : []);
            var validUnits = unitArr.map(Number).filter(function(u){ return u >= 1 && u <= 12; });
            if (validUnits.length) {
              startP = Math.min.apply(null, validUnits);
              endP = Math.max.apply(null, validUnits);
            } else {
              startP = timeToPeriod(a.startTime, false);
              endP = timeToPeriod(a.endTime, true) || startP;
            }
          }
          if (!(startP >= 1 && startP <= 12)) continue;
          if (!(endP >= startP && endP <= 12)) {
            var periodsCnt = parseInt(a.periods || 0, 10);
            endP = periodsCnt > 1 ? (startP + periodsCnt - 1) : startP;
          }
          startP = Math.min(10, Math.max(1, startP));
          endP = Math.min(10, Math.max(startP, endP));

          var wIdx = extractWeekIndexes(a);
          if (!wIdx.length) {
            wIdx = parseWeeksBitmask(a.validWeeks || a.vaildWeeks || a.weeks);
          }
          var wMeta = parseWeeksExpr(a.weeksStr || a.weekStr || (typeof a.weeks === 'string' && !/^[01]{8,}$/.test(a.weeks) ? a.weeks : ''));
          var activeWeeks = wIdx.length ? wIdx : wMeta.activeWeeks;
          var sw = activeWeeks.length ? activeWeeks[0] : wMeta.startWeek;
          var ew = activeWeeks.length ? activeWeeks[activeWeeks.length - 1] : wMeta.endWeek;
          var parity = 0;
          if (activeWeeks.length >= 2) {
            var allOdd = activeWeeks.every(function(n){ return n % 2 === 1; });
            var allEven = activeWeeks.every(function(n){ return n % 2 === 0; });
            if (allOdd) parity = 1;
            else if (allEven) parity = 2;
          } else if (!activeWeeks.length) {
            parity = wMeta.weekParity;
          }

          var room = extractName(a.room || a.roomName || a.classroom || a.customPlace || a.roomText || a.place || a.address);
          if (!room && expName && expName !== name) room = expName;
          if (!room) room = '主校区教学楼';
          var building = extractName(a.building || a.campus);
          if (building && room.indexOf(building) === -1 && room !== '主校区教学楼' && !/^[东西南北物图体实]/.test(room)) {
            room = building + ' ' + room;
          }
          var credit = parseFloat(a.credits || a.credit || (a.course && a.course.credits) || 3.0) || 3.0;
          var weeksLbl = wMeta.weeksLabel || formatWeeksLabelFromArray(activeWeeks) || (sw === ew ? (sw + '周') : (sw + '-' + ew + '周'));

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
            weeksLabel: weeksLbl,
            activeWeeks: activeWeeks,
            credit: credit
          });
        }
        return out;
      }

      function extractFromScheduleDatum(obj) {
        if (!obj || typeof obj !== 'object') return [];
        if (!Array.isArray(obj.scheduleList) || obj.scheduleList.length === 0) return [];
        var lessonMap = {};
        if (Array.isArray(obj.lessonList)) {
          for (var li = 0; li < obj.lessonList.length; li++) {
            var l = obj.lessonList[li];
            if (l && l.id !== undefined && l.id !== null) lessonMap[String(l.id)] = l;
          }
        }
        var grouped = {};
        var order = [];
        for (var i = 0; i < obj.scheduleList.length; i++) {
          var s = obj.scheduleList[i];
          if (!s || typeof s !== 'object') continue;
          var lesson = (s.lessonId !== undefined && s.lessonId !== null) ? lessonMap[String(s.lessonId)] : null;
          var name = extractName(s.courseName || (lesson && (lesson.courseName || lesson.course || lesson.name)) || s.lessonName || s.name).trim();
          if (!name) continue;
          var weekday = parseInt(s.weekday || s.dayOfWeek || 0, 10);
          if (!(weekday >= 1 && weekday <= 7)) continue;
          var startP = parseInt(s.startUnit || s.startPeriod || s.startSection || 0, 10) || timeToPeriod(s.startTime, false);
          var endP = parseInt(s.endUnit || s.endPeriod || s.endSection || 0, 10) || timeToPeriod(s.endTime, true);
          if (!(startP >= 1 && startP <= 12)) continue;
          if (!(endP >= startP && endP <= 12)) {
            var pCnt = parseInt(s.periods || 0, 10);
            endP = pCnt > 1 ? (startP + pCnt - 1) : startP;
          }
          startP = Math.min(10, Math.max(1, startP));
          endP = Math.min(10, Math.max(startP, endP));

          var room = extractName(s.room || s.roomName || s.customPlace || s.place) || '主校区教学楼';
          var teacher = extractTeachers(s) || (lesson ? extractTeachers(lesson) : '');
          var credit = parseFloat((lesson && (lesson.credits || lesson.credit || (lesson.course && lesson.course.credits))) || s.credits || 3.0) || 3.0;
          var wArr = extractWeekIndexes(s);
          if (!wArr.length && s.weeksStr) wArr = parseWeeksExpr(s.weeksStr).activeWeeks;

          var key = name + '|' + weekday + '|' + startP + '|' + endP + '|' + room + '|' + teacher;
          if (!grouped[key]) {
            grouped[key] = {
              name: name, location: room, teacher: teacher,
              dayOfWeek: weekday, startPeriod: startP, endPeriod: endP,
              credit: credit, weeksMap: {}
            };
            order.push(key);
          }
          for (var wi = 0; wi < wArr.length; wi++) {
            grouped[key].weeksMap[wArr[wi]] = true;
          }
        }
        var out = [];
        for (var oi = 0; oi < order.length; oi++) {
          var g = grouped[order[oi]];
          var weeks = Object.keys(g.weeksMap).map(Number).filter(function(n){ return n >= 1 && n <= 25; }).sort(function(a, b){ return a - b; });
          var sw = weeks.length ? weeks[0] : 1;
          var ew = weeks.length ? weeks[weeks.length - 1] : 18;
          var parity = 0;
          if (weeks.length >= 2) {
            if (weeks.every(function(n){ return n % 2 === 1; })) parity = 1;
            else if (weeks.every(function(n){ return n % 2 === 0; })) parity = 2;
          }
          out.push({
            name: g.name,
            location: g.location,
            teacher: g.teacher,
            dayOfWeek: g.dayOfWeek,
            startPeriod: g.startPeriod,
            endPeriod: g.endPeriod,
            startWeek: sw,
            endWeek: ew,
            weekParity: parity,
            weeksLabel: formatWeeksLabelFromArray(weeks),
            activeWeeks: weeks,
            credit: g.credit
          });
        }
        return out;
      }

      function extractFromAnyJsonObject(obj) {
        if (!obj || typeof obj !== 'object') return [];
        var out = [];
        var datumItems = extractFromScheduleDatum(obj);
        if (datumItems.length > 0) out = out.concat(datumItems);

        if (Array.isArray(obj.studentTableVms)) {
          for (var i = 0; i < obj.studentTableVms.length; i++) {
            var vm = obj.studentTableVms[i];
            if (!vm) continue;
            var acts = normalizeActivities(vm.activities);
            if (acts.length > 0) {
              out = out.concat(acts);
            } else if (Array.isArray(vm.arrangeInfo)) {
              out = out.concat(normalizeActivities(vm.arrangeInfo));
            }
            if (Array.isArray(vm.virtualActivities)) out = out.concat(normalizeActivities(vm.virtualActivities));
            if (Array.isArray(vm.experimentActivities)) out = out.concat(normalizeActivities(vm.experimentActivities));
          }
        }
        if (Array.isArray(obj.courseTableVms)) {
          for (var ci = 0; ci < obj.courseTableVms.length; ci++) {
            var cvm = obj.courseTableVms[ci];
            if (cvm) out = out.concat(normalizeActivities(cvm.activities));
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

      function isClassRosterLine(s) {
        if (!s) return false;
        return /^全校$|人数\s*[:：]|\d{2,4}级|级\d*班|;\s*|；\s*|卓越工程师|\d+班$|实验班$|全校公选/.test(s);
      }

      /**
       * 郑大 jwxt 单元格精准锚点解析：
       * 支持全角/半角括号、多段单双周 `(1~5(单),6~16(双)周)`、单节 `(5节)`、同一课程下多个时间锚点（含实验多批次）
       * 及同格多门课，避免误吞下一门课程名或误过滤含"专业"字样的课程。
       */
      function parseZzuCellText(cellText, day, fallbackStartP, fallbackEndP) {
        var out = [];
        var normalized = String(cellText || '')
          .replace(/\r\n/g, '\n')
          .replace(/（/g, '(').replace(/）/g, ')')
          .replace(/周\)\s*\n\s*\(/g, '周)(')
          .replace(/-\s*\n\s*(\d+节\))/g, '-$1')
          .replace(/(\d+)\s*-\s*\n\s*(\d+)/g, '$1-$2')
          // Split multiple anchors that got glued on a single line
          .replace(/([^\n])\s+((?:#\d+\s*)?\((?:[^()]+|\([^()]*\))*周(?:\([单双]\)|[单双])?\)\s*\(第?\d{1,2}(?:\s*[-~,，]\s*\d{1,2})*节\))/g, '$1\n$2');

        var lines = normalized.split('\n').map(function(l){ return l.trim(); }).filter(Boolean);
        if (lines.length === 0) return out;

        var anchorRe = /(?:#\d+\s*)?\(((?:[^()]+|\([^()]*\))*周(?:\([单双]\)|[单双])?)\)\s*\(第?(\d{1,2})(?:\s*[-~,，]\s*(\d{1,2}))*节\)\s*(.*)/;
        var codeRe = /^\(?\d{4,}[-_]\d+\)?$/;

        // Rejoin lines where "(...周)(...节)" or "(Ⅰ)/(Ⅱ)" got wrapped mid-line
        var merged = [];
        for (var i = 0; i < lines.length; i++) {
          var line = lines[i];
          if (merged.length > 0 && /^第?\d{1,2}(?:[-~,，]\d{1,2})*节\)/.test(line)) {
            merged[merged.length - 1] = merged[merged.length - 1] + line;
          } else if (merged.length > 0 && /^\(?[ⅠⅡⅢⅣI1-4]+\)$/.test(line)) {
            merged[merged.length - 1] = merged[merged.length - 1] + line;
          } else if (merged.length > 0 && /^\)$/.test(line)) {
            merged[merged.length - 1] = merged[merged.length - 1] + line;
          } else if (merged.length > 0 && /周\)\s*\(第?\d{1,2}(?:\s*[-~,，]\s*\d{1,2})*节\)\s*$/.test(merged[merged.length - 1]) && !isClassRosterLine(line) && !anchorRe.test(line) && !codeRe.test(line)) {
            merged[merged.length - 1] = merged[merged.length - 1] + ' ' + line;
          } else {
            merged.push(line);
          }
        }

        // Append continuation room/teacher fragments right after an anchor line
        // Handles real ZZU wraps like "北3_10\n5 李伦", "中心体育\n馆 李庆彪", "袁婷\n婷", "(30\n2) 人数:30/30"
        // while strictly avoiding stealing the next course's name.
        for (var mIdx = 0; mIdx < merged.length - 1; mIdx++) {
          var curAm = merged[mIdx].match(anchorRe);
          if (!curAm) continue;
          var curTail = (curAm[4] || '').trim();
          var nextL = merged[mIdx + 1];
          var afterNext = merged[mIdx + 2] || '';
          var nextLooksLikeNewCourse = codeRe.test(afterNext) || anchorRe.test(afterNext);
          if (!nextL || nextLooksLikeNewCourse || anchorRe.test(nextL) || codeRe.test(nextL)) continue;

          var isWrappedFragment =
            /^[\u4e00-\u9fa5]$/.test(nextL) ||
            /^\d{1,3}\s+[\u4e00-\u9fa5·]{2,4}$/.test(nextL) ||
            /^[馆楼室场]\s+[\u4e00-\u9fa5·]{2,4}$/.test(nextL) ||
            /^\d{1,3}\)(?:\s*人数.*)?$/.test(nextL);
          var tailIncomplete = curTail === '' || /[-_]$/.test(curTail) || /^(主校区|南校区|北校区|东校区)$/.test(curTail);

          if (isWrappedFragment) {
            merged[mIdx] = merged[mIdx] + nextL;
            merged.splice(mIdx + 1, 1);
            mIdx--;
          } else if (tailIncomplete && !isClassRosterLine(nextL) && nextL.length <= 20) {
            merged[mIdx] = merged[mIdx] + ' ' + nextL;
            merged.splice(mIdx + 1, 1);
            mIdx--;
          }
        }

        var lastCourseName = '';
        for (var idx = 0; idx < merged.length; idx++) {
          var am = merged[idx].match(anchorRe);
          if (!am) {
            if (isClassRosterLine(merged[idx])) lastCourseName = '';
            continue;
          }

          var wMeta = parseWeeksExpr(am[1]);
          var startP = Math.min(10, Math.max(1, parseInt(am[2], 10) || fallbackStartP));
          var endP = Math.min(10, Math.max(startP, parseInt(am[3], 10) || startP));
          var tailInfo = splitZzuTail(am[4]);

          // Walk backward to find the course name (stitching wrapped title lines, inheriting lastCourseName for sibling anchors)
          var titleParts = [];
          var hitPrevAnchor = false;
          for (var b = idx - 1; b >= Math.max(0, idx - 5); b--) {
            var cand = merged[b];
            if (codeRe.test(cand)) continue;
            if (anchorRe.test(cand)) { hitPrevAnchor = true; break; }
            if (isClassRosterLine(cand)) break;
            if (cand.length >= 2) {
              titleParts.unshift(cand.replace(/^[★※•·\s]+/, '').replace(/\s+\d{5,}.*$/, '').trim());
              if (titleParts.length >= 2 || cand.indexOf('《') !== -1 || titleParts[0].length >= 4) {
                // Keep stitching only if previous line clearly looks like the unfinished start of the same title
                if (b > 0 && !codeRe.test(merged[b - 1]) && !anchorRe.test(merged[b - 1]) && !isClassRosterLine(merged[b - 1]) &&
                    (cand.indexOf('》') !== -1 || /^\(?[ⅠⅡⅢⅣI1-4]/.test(cand) || merged[b - 1].indexOf('《') !== -1)) {
                  continue;
                }
                break;
              }
            }
          }
          var courseName = titleParts.join('').trim();
          if (!courseName && hitPrevAnchor && lastCourseName) {
            courseName = lastCourseName;
          }
          if (!courseName) continue;
          lastCourseName = courseName;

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
            activeWeeks: wMeta.activeWeeks,
            credit: 3.0
          });
        }
        return out;
      }

      function directRowsOfTable(table) {
        var rows = [];
        var children = table.children || [];
        for (var i = 0; i < children.length; i++) {
          var tag = children[i].tagName;
          if (tag === 'TR') {
            rows.push(children[i]);
          } else if (tag === 'THEAD' || tag === 'TBODY' || tag === 'TFOOT') {
            var sub = children[i].children || [];
            for (var j = 0; j < sub.length; j++) {
              if (sub[j].tagName === 'TR') rows.push(sub[j]);
            }
          }
        }
        return rows.length ? rows : Array.prototype.slice.call(table.querySelectorAll('tr'));
      }

      function directCellsOfRow(row) {
        var cells = [];
        var children = row.children || [];
        for (var i = 0; i < children.length; i++) {
          var tag = children[i].tagName;
          if (tag === 'TD' || tag === 'TH') cells.push(children[i]);
        }
        return cells;
      }

      function inferRowPeriod(positioned, fallbackPeriod) {
        for (var i = 0; i < Math.min(2, positioned.length); i++) {
          var t = (positioned[i].text || '').replace(/\s+/g, '');
          var m = t.match(/^第?(\d{1,2})节?$/);
          if (m) {
            var n = parseInt(m[1], 10);
            if (n >= 1 && n <= 10) return n;
          }
        }
        return fallbackPeriod;
      }

      function isElementVisible(el, doc) {
        try {
          if (!el) return false;
          var view = doc && doc.defaultView;
          if (view && typeof view.getComputedStyle === 'function') {
            var cur = el;
            while (cur && cur.nodeType === 1) {
              var cs = view.getComputedStyle(cur);
              if (cs && (cs.display === 'none' || cs.visibility === 'hidden')) return false;
              cur = cur.parentElement;
            }
          }
          if (el.style && (el.style.display === 'none' || el.style.visibility === 'hidden')) return false;
        } catch (e) {}
        return true;
      }

      function parseDomTablesWithMatrix(doc) {
        var found = [];
        var tables = doc.querySelectorAll('table');
        for (var t = 0; t < tables.length; t++) {
          var table = tables[t];
          if (!isElementVisible(table, doc)) continue;
          var txt = table.innerText || '';
          if (txt.indexOf('星期一') === -1 && txt.indexOf('周一') === -1) continue;
          var rows = directRowsOfTable(table);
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
            var cells = directCellsOfRow(rows[r]);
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

            var startP = inferRowPeriod(positioned, Math.min(10, Math.max(1, r - headerRowIdx)));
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

      function mergeJsonWithDomItems(jsonItems, domItems) {
        if (!domItems || domItems.length === 0) return jsonItems;
        if (!jsonItems || jsonItems.length === 0) return domItems;

        function normName(s) {
          return String(s || '')
            .replace(/[《》()（）\s·•★※]/g, '')
            .replace(/Ⅰ/g, 'I').replace(/Ⅱ/g, 'II').replace(/Ⅲ/g, 'III').replace(/Ⅳ/g, 'IV')
            .toLowerCase();
        }

        function weeksOf(it) {
          if (Array.isArray(it.activeWeeks) && it.activeWeeks.length > 0) return it.activeWeeks.slice();
          var arr = [];
          for (var w = it.startWeek || 1; w <= (it.endWeek || 18); w++) {
            if (it.weekParity === 1 && w % 2 !== 1) continue;
            if (it.weekParity === 2 && w % 2 !== 0) continue;
            arr.push(w);
          }
          return arr;
        }

        function periodsOverlap(a, b) {
          return a.dayOfWeek === b.dayOfWeek && a.startPeriod <= b.endPeriod && b.startPeriod <= a.endPeriod;
        }

        function namesSimilar(a, b) {
          var na = normName(a), nb = normName(b);
          if (!na || !nb) return false;
          return na === nb || na.indexOf(nb) !== -1 || nb.indexOf(na) !== -1;
        }

        // Lossless enrichment ONLY:
        // Never blindly append unmatched DOM rows (prevents duplicate/extra courses and keeps 课表 & 全部课程 identical).
        // Only upgrade generic placeholder rooms ("主校区教学楼") using matching DOM lab/room entries,
        // and ALWAYS preserve any weeks of the JSON item not covered by DOM (zero dropped weeks).
        var result = [];
        for (var i = 0; i < jsonItems.length; i++) {
          var ji = jsonItems[i];
          var isGenericRoom = !ji.location || ji.location === '主校区教学楼' || /^(主校区|南校区|北校区|东校区)$/.test(ji.location);
          if (!isGenericRoom) {
            result.push(ji);
            continue;
          }

          var jWeeks = weeksOf(ji);
          var jWeekSet = {};
          for (var jw = 0; jw < jWeeks.length; jw++) jWeekSet[jWeeks[jw]] = true;

          var matchedSpecific = [];
          var coveredSet = {};
          for (var d = 0; d < domItems.length; d++) {
            var di = domItems[d];
            if (!di.location || di.location === '主校区教学楼') continue;
            if (!periodsOverlap(ji, di) || !namesSimilar(ji.name, di.name)) continue;
            var dWeeks = weeksOf(di).filter(function(w) { return !!jWeekSet[w] && !coveredSet[w]; });
            if (dWeeks.length === 0) continue;
            for (var dw = 0; dw < dWeeks.length; dw++) coveredSet[dWeeks[dw]] = true;
            matchedSpecific.push({
              name: ji.name,
              location: di.location,
              teacher: ji.teacher || di.teacher || '',
              dayOfWeek: ji.dayOfWeek,
              startPeriod: ji.startPeriod,
              endPeriod: ji.endPeriod,
              startWeek: dWeeks[0],
              endWeek: dWeeks[dWeeks.length - 1],
              weekParity: dWeeks.length >= 2 && dWeeks.every(function(n){ return n % 2 === 1; }) ? 1 : (dWeeks.length >= 2 && dWeeks.every(function(n){ return n % 2 === 0; }) ? 2 : 0),
              weeksLabel: formatWeeksLabelFromArray(dWeeks),
              activeWeeks: dWeeks,
              credit: ji.credit
            });
          }

          if (matchedSpecific.length === 0) {
            result.push(ji);
          } else {
            for (var ms = 0; ms < matchedSpecific.length; ms++) {
              result.push(matchedSpecific[ms]);
            }
            // Keep any uncovered weeks from the JSON item intact so NO week is ever lost!
            var remainingWeeks = jWeeks.filter(function(w) { return !coveredSet[w]; });
            if (remainingWeeks.length > 0) {
              result.push({
                name: ji.name,
                location: ji.location,
                teacher: ji.teacher,
                dayOfWeek: ji.dayOfWeek,
                startPeriod: ji.startPeriod,
                endPeriod: ji.endPeriod,
                startWeek: remainingWeeks[0],
                endWeek: remainingWeeks[remainingWeeks.length - 1],
                weekParity: remainingWeeks.length >= 2 && remainingWeeks.every(function(n){ return n % 2 === 1; }) ? 1 : (remainingWeeks.length >= 2 && remainingWeeks.every(function(n){ return n % 2 === 0; }) ? 2 : 0),
                weeksLabel: formatWeeksLabelFromArray(remainingWeeks),
                activeWeeks: remainingWeeks,
                credit: ji.credit
              });
            }
          }
        }
        return result;
      }

      var docs = [], wins = [];
      collectFrames(window, docs, wins);
      var semesterStartDate = findSemesterStartDate(docs);

      // Parse visible schedule-grid DOM tables (skips hidden tabs & "全部课程" list table automatically)
      var domItems = [];
      for (var dm = 0; dm < docs.length; dm++) {
        domItems = domItems.concat(parseDomTablesWithMatrix(docs[dm]));
      }

      // 1. Check passively captured official XHR/Fetch payloads — prefer the LATEST complete dataset
      // so switching semesters never falls back to a stale older semester with more courses.
      try {
        var root = window.top || window;
        var payloads = root.__ZZU_CAPTURED_COURSE_PAYLOADS__ || [];
        var bestItems = [];
        var bestSource = '教务官方 JSON 接口（高精度）';
        var fallbackItems = [];
        var fallbackSource = '教务官方 JSON 接口（高精度）';
        for (var p = payloads.length - 1; p >= 0; p--) {
          var payloadUrl = String(payloads[p].url || '');
          var extracted = extractFromAnyJsonObject(payloads[p].data);
          if (extracted.length === 0) continue;
          var isDatum = payloadUrl.indexOf('schedule-table/datum') !== -1 ||
            (payloads[p].data && payloads[p].data.result && Array.isArray(payloads[p].data.result.scheduleList));
          var isTableApi = isDatum ||
            payloadUrl.indexOf('course-table/get-data') !== -1 ||
            !!(payloads[p].data && (payloads[p].data.studentTableVms || (payloads[p].data.result && payloads[p].data.result.studentTableVms)));
          var srcLabel = isDatum ? '教务官方实时排课接口（含调停课）' : '教务官方 JSON 接口（高精度）';
          if (isTableApi && extracted.length >= 3) {
            bestItems = extracted;
            bestSource = srcLabel;
            break;
          }
          if (extracted.length > fallbackItems.length) {
            fallbackItems = extracted;
            fallbackSource = srcLabel;
          }
        }
        if (bestItems.length === 0 && fallbackItems.length > 0) {
          bestItems = fallbackItems;
          bestSource = fallbackSource;
        }
        if (bestItems.length > 0) {
          var fused = mergeJsonWithDomItems(bestItems, domItems);
          return JSON.stringify({
            source: bestSource,
            semesterStartDate: semesterStartDate,
            items: fused
          });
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
              items: mergeJsonWithDomItems(fromWin, domItems)
            });
          }
        } catch (e) {}
      }

      // 3. ZZU-calibrated 2D occupancy-matrix + exact time-anchor parser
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

      function toNumericScore(raw, isFallbackScan) {
        var s = (raw || '').replace(/\s+/g, '').trim();
        if (!s) return null;
        var upper = s.toUpperCase();
        // 先判负向等级，避免 "不及格"/"不合格"/"不通过" 被 "及格"/"合格"/"通过" 误命中
        if (s.indexOf('不及格') !== -1 || s.indexOf('不合格') !== -1 || s.indexOf('不通过') !== -1 ||
            s.indexOf('缺考') !== -1 || s.indexOf('作弊') !== -1 || upper === 'E' || upper === 'F') {
          return 0;
        }
        if (s === '优' || s.indexOf('优秀') !== -1 || upper === 'A' || upper === 'A+' || upper === 'A-') return 95;
        if (s === '良' || s.indexOf('良好') !== -1 || upper === 'B' || upper === 'B+' || upper === 'B-') return 85;
        if (s.indexOf('通过') !== -1 || upper === 'P' || upper === 'PASS' || upper === 'PASSED') return 80;
        if (s === '中' || s.indexOf('中等') !== -1 || upper === 'C' || upper === 'C+' || upper === 'C-') return 75;
        if (s.indexOf('及格') !== -1 || s.indexOf('合格') !== -1 || upper === 'D') return 65;
        // 严格匹配纯数字成绩，避免把 "2024-2025"、"1-16周" 或兜底扫描时的绩点列(0~5.0)误识为成绩
        if (/^\d{1,3}(?:\.\d+)?$/.test(s)) {
          var num = parseFloat(s);
          if (!isNaN(num) && num >= 0 && num <= 100) {
            if (isFallbackScan && num > 0 && num <= 5.0 && s.indexOf('.') !== -1) return null;
            return Math.round(num);
          }
        }
        return null;
      }

      var seen = {};
      function isElectiveNoGpaText(txt) {
        return /(公选|公共选修|任选|任意选修|通识选修|校级选修|全校选修|不计绩点|无绩点)/.test(txt || '');
      }

      function parseOfficialGpaCell(raw) {
        var s = (raw || '').replace(/\s+/g, '').trim();
        if (!s || s === '-' || s === '--' || s === '/' || s === '无' || s.indexOf('不计') !== -1 || s.toUpperCase() === 'N/A') {
          return { present: false, value: null };
        }
        if (/^\d(?:\.\d{1,2})?$/.test(s)) {
          var v = parseFloat(s);
          if (!isNaN(v) && v >= 0 && v <= 5.0) return { present: true, value: v };
        }
        return { present: false, value: null };
      }

      function extractFromHeaderAndRows(headers, dataRows) {
        var joined = headers.join('|');
        if ((joined.indexOf('课程') === -1 && joined.indexOf('科目') === -1) ||
            (joined.indexOf('学分') === -1 && joined.indexOf('成绩') === -1 && joined.indexOf('最终') === -1)) {
          return;
        }
        var nameIdx = -1, creditIdx = -1, scoreIdx = -1, gpaIdx = -1, catIdx = -1, semIdx = -1, yearIdx = -1;
        var skipIdxMap = {};
        for (var i = 0; i < headers.length; i++) {
          var h = headers[i];
          if (nameIdx === -1 && (h.indexOf('课程名称') !== -1 || h === '课程' || h === '课程名')) nameIdx = i;
          if (creditIdx === -1 && h.indexOf('学分') !== -1 && h.indexOf('绩点') === -1) creditIdx = i;
          if (gpaIdx === -1 && h.indexOf('绩点') !== -1 && h.indexOf('学分绩点') === -1) gpaIdx = i;
          if (catIdx === -1 && (h.indexOf('类别') !== -1 || h.indexOf('性质') !== -1 || h.indexOf('类型') !== -1)) catIdx = i;
          if (semIdx === -1 && (h.indexOf('学年学期') !== -1 || h === '学期' || h === '开课学期' || h === '修读学期')) semIdx = i;
          if (yearIdx === -1 && h === '学年') yearIdx = i;
          if (h.indexOf('绩点') !== -1 || h.indexOf('序号') !== -1 || h.indexOf('代码') !== -1 ||
              h.indexOf('编号') !== -1 || h.indexOf('学年') !== -1 || h.indexOf('学期') !== -1 || h.indexOf('学时') !== -1) {
            skipIdxMap[i] = true;
          }
          if (h.indexOf('最终') !== -1) {
            scoreIdx = i;
          } else if (scoreIdx === -1 && (h === '总评成绩' || h === '总成绩' || h === '综合成绩' || h === '百分制成绩' || h === '课程成绩' || h === '成绩' || h === '总评')) {
            scoreIdx = i;
          }
        }
        if (nameIdx === -1) return;

        for (var rr = 0; rr < dataRows.length; rr++) {
          var tds = dataRows[rr].querySelectorAll('td');
          if (tds.length <= nameIdx) continue;
          var name = (tds[nameIdx].innerText || '').trim();
          if (!name || name === '总计' || name === '合计') continue;
          var credit = creditIdx >= 0 && tds[creditIdx] ? parseFloat((tds[creditIdx].innerText || '').trim()) : 2.0;
          if (isNaN(credit) || credit <= 0) credit = 2.0;
          var score = scoreIdx >= 0 && tds[scoreIdx] ? toNumericScore(tds[scoreIdx].innerText, false) : null;
          if (score === null) {
            for (var k = tds.length - 1; k >= 0; k--) {
              if (k === nameIdx || k === creditIdx || skipIdxMap[k]) continue;
              var tryScore = toNumericScore(tds[k].innerText, true);
              if (tryScore !== null) { score = tryScore; break; }
            }
          }
          if (score === null) continue;

          var catText = (catIdx >= 0 && tds[catIdx]) ? (tds[catIdx].innerText || '').trim() : '';
          var rowText = (dataRows[rr].innerText || '');
          var isElectiveNoGpa = isElectiveNoGpaText(catText) || isElectiveNoGpaText(rowText);
          var countInGpa = true;
          var officialGp = null;

          if (gpaIdx >= 0 && tds[gpaIdx]) {
            var gpInfo = parseOfficialGpaCell(tds[gpaIdx].innerText);
            if (!gpInfo.present) {
              // 绩点列为空 / "-" / "无" => 该课程不计绩点（常见于公选/通识选修）
              countInGpa = false;
            } else if (gpInfo.value > 0) {
              countInGpa = true;
              officialGp = gpInfo.value;
            } else {
              // 绩点列为 0：及格课却为 0 绩点说明不计入 GPA；不及格的公选也不计入 GPA
              countInGpa = (score < 60 && !isElectiveNoGpa);
              if (countInGpa) officialGp = 0;
            }
          } else if (isElectiveNoGpa) {
            countInGpa = false;
          }

          var semRaw = '';
          if (yearIdx >= 0 && semIdx >= 0 && yearIdx !== semIdx && tds[yearIdx] && tds[semIdx]) {
            semRaw = ((tds[yearIdx].innerText || '').trim() + '-' + (tds[semIdx].innerText || '').trim());
          } else if (semIdx >= 0 && tds[semIdx]) {
            semRaw = (tds[semIdx].innerText || '').trim();
          }

          var dedupeKey = semRaw + '_' + name + '_' + credit + '_' + score;
          if (!seen[dedupeKey]) {
            seen[dedupeKey] = true;
            results.push({
              name: name,
              credit: credit,
              score: score,
              countInGpa: countInGpa,
              officialGradePoint: officialGp,
              semester: semRaw
            });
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
      .filter { it.name.isNotBlank() && it.dayOfWeek in 1..7 && it.startPeriod in 1..12 }
      .map { item ->
        val cleanName = item.name.trim()
        val colorIdx = colorByName.getOrPut(cleanName) { colorByName.size % 6 }
        val startP = item.startPeriod.coerceIn(1, 12)
        val endP = item.endPeriod.coerceIn(startP, 12)
        val exactWeeks = when {
          item.activeWeeks.isNotEmpty() -> item.activeWeeks.filter { it in 1..25 }.distinct().sorted()
          item.weeksLabel.isNotBlank() -> ZzuScheduleMeta.parseActiveWeeks(item.weeksLabel)
          else -> emptyList()
        }
        val startW = (exactWeeks.minOrNull() ?: item.startWeek).coerceIn(1, 25)
        val endW = (exactWeeks.maxOrNull() ?: item.endWeek).coerceIn(startW, 25)
        val parity = if (exactWeeks.size >= 2) {
          when {
            exactWeeks.all { it % 2 == 1 } -> 1
            exactWeeks.all { it % 2 == 0 } -> 2
            else -> 0
          }
        } else {
          item.weekParity.coerceIn(0, 2)
        }
        val cleanLabel = item.weeksLabel.trim().ifBlank {
          if (exactWeeks.isNotEmpty()) ZzuScheduleMeta.formatActiveWeeksLabel(exactWeeks) else ""
        }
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
          weekParity = parity,
          weeksLabel = cleanLabel,
          activeWeeks = exactWeeks,
          credit = item.credit.coerceIn(0.25, 20.0),
          colorIndex = colorIdx,
        )
      }
      .distinctBy { "${it.name}|${it.dayOfWeek}|${it.startPeriod}-${it.endPeriod}|${it.weekSignature()}|${it.location}" }
      .sortedWith(compareBy<CourseItem> { it.dayOfWeek }.thenBy { it.startPeriod }.thenBy { it.startWeek })

    return CourseExtractionResult(
      sourceLabel = source,
      courses = items,
      semesterStartDateIso = semesterStart,
    )
  }

  fun parseExtractedCoursesJson(rawResult: String): List<CourseItem> =
    parseExtractedCoursesResult(rawResult).courses

  fun normalizeSemesterLabel(raw: String): String {
    val s = raw.trim()
    if (s.isBlank()) return ""
    val m = SEMESTER_EXTRACT_REGEX.find(s)
    if (m != null) {
      val years = (m.groupValues[1].ifBlank { m.groupValues[3] }).replace(Regex("\\s+"), "")
        .replace("~", "-").replace("～", "-").replace("/", "-")
      val termRaw = (m.groupValues[2].ifBlank { m.groupValues[4] }).trim()
      val term = when (termRaw) {
        "1", "一", "秋", "上" -> "1"
        "2", "二", "春", "下" -> "2"
        "3", "三", "夏", "暑" -> "3"
        else -> termRaw
      }
      return "$years-$term"
    }
    return s.replace(Regex("\\s+"), " ").take(24)
  }

  private val SEMESTER_EXTRACT_REGEX = Regex(
    """(20\d{2}\s*[-~～/]\s*20\d{2})\s*(?:学年)?\s*[-()（）\s]*第?\s*([123一二三春夏秋上下])\s*学期?|(20\d{2}\s*[-~～/]\s*20\d{2})\s*[-()（）]\s*([123])""",
  )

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
          credit = item.credit.coerceIn(0.25, 20.0),
          score = item.score.coerceIn(0, 100),
          isLocked = true,
          countInGpa = item.countInGpa,
          officialGradePoint = item.officialGradePoint?.takeIf { it in 0.0..5.0 },
          semester = normalizeSemesterLabel(item.semester),
        )
      }
  }

  /**
   * 兜底解析：支持新版树维 JSON、郑大新版课表复制块（`(周次)(节次)主校区 教室 教师`）、
   * 老版 EAMS HTML（TaskActivity）以及常规单行文本/CSV。
   */
  fun parseCoursesFromTextOrHtml(content: String): List<CourseItem> {
    val trimmed = content.trim()
    if (trimmed.contains("studentTableVms") ||
      trimmed.contains("courseTableVms") ||
      (trimmed.contains("\"scheduleList\"") && trimmed.contains("\"lessonList\"")) ||
      (trimmed.contains("\"activities\"") && (trimmed.contains("\"weekday\"") || trimmed.contains("\"startUnit\"")))
    ) {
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

      val credit = tokens.lastOrNull()?.toDoubleOrNull()?.takeIf { it in 0.25..20.0 } ?: 3.0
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
    val anchorRegex = Regex("""(?:#\d+\s*)?\(((?:[^()]+|\([^()]*\))*周(?:\([单双]\)|[单双])?)\)\s*\(第?(\d{1,2})(?:\s*[-~,，]\s*(\d{1,2}))*节\)\s*(.*)""")
    val codeRegex = Regex("""^\(?\d{4,}[-_]\d+\)?$""")
    val dayHeaderRegex = Regex("""^(?:星期|周)([一二三四五六日天1-7])$""")
    val rosterRegex = Regex("""^全校$|人数\s*[:：]|\d{2,4}级|级\d*班|;\s*|；\s*|卓越工程师|\d+班$|实验班$|全校公选""")

    val normalized = content
      .replace("\r\n", "\n")
      .replace("（", "(")
      .replace("）", ")")
      .replace(Regex("""([^\n])\s+((?:#\d+\s*)?\((?:[^()]+|\([^()]*\))*周(?:\([单双]\)|[单双])?\)\s*\(第?\d{1,2}(?:\s*[-~,，]\s*\d{1,2})*节\))"""), "$1\n$2")

    val rawLines = normalized.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    val merged = mutableListOf<String>()
    for (line in rawLines) {
      if (merged.isNotEmpty() && Regex("""^\(?[ⅠⅡⅢⅣI1-4]+\)$""").matches(line)) {
        merged[merged.lastIndex] = merged.last() + line
      } else if (merged.isNotEmpty() && line == ")") {
        merged[merged.lastIndex] = merged.last() + line
      } else if (merged.isNotEmpty() && Regex("""^第?\d{1,2}(?:[-~,，]\d{1,2})*节\)$""").matches(line)) {
        merged[merged.lastIndex] = merged.last() + line
      } else {
        merged.add(line)
      }
    }

    // Rejoin wrapped room/teacher fragments right after anchor lines (e.g. "北3_10\n5 李伦", "中心体育\n馆 李庆彪", "袁婷\n婷", "(30\n2) 人数:30/30")
    var mIdx = 0
    while (mIdx < merged.size - 1) {
      val curAm = anchorRegex.find(merged[mIdx])
      if (curAm != null) {
        val nextL = merged[mIdx + 1]
        val afterNext = merged.getOrNull(mIdx + 2).orEmpty()
        val nextLooksLikeNewCourse = codeRegex.matches(afterNext) || anchorRegex.containsMatchIn(afterNext)
        val isWrappedFrag = !nextLooksLikeNewCourse && !anchorRegex.containsMatchIn(nextL) && !codeRegex.matches(nextL) && (
          Regex("""^[\u4e00-\u9fa5]$""").matches(nextL) ||
            Regex("""^\d{1,3}\s+[\u4e00-\u9fa5·]{2,4}$""").matches(nextL) ||
            Regex("""^[馆楼室场]\s+[\u4e00-\u9fa5·]{2,4}$""").matches(nextL) ||
            Regex("""^\d{1,3}\)(?:\s*人数.*)?$""").matches(nextL)
          )
        if (isWrappedFrag) {
          merged[mIdx] = merged[mIdx] + nextL
          merged.removeAt(mIdx + 1)
          continue
        }
      }
      mIdx++
    }

    var currentDay = defaultDayOfWeek.coerceIn(1, 7)
    var lastCourseName = ""
    val colorByName = linkedMapOf<String, Int>()
    val out = mutableListOf<CourseItem>()

    for (idx in merged.indices) {
      val dayHeader = dayHeaderRegex.find(merged[idx])
      if (dayHeader != null) {
        chineseDayToInt(dayHeader.groupValues[1].first())?.let { currentDay = it }
        lastCourseName = ""
        continue
      }
      val am = anchorRegex.find(merged[idx])
      if (am == null) {
        if (rosterRegex.containsMatchIn(merged[idx])) lastCourseName = ""
        continue
      }
      val weeksRaw = am.groupValues[1].replace(" ", "")
      val exactWeeks = ZzuScheduleMeta.parseActiveWeeks(weeksRaw)
      val parity = if (exactWeeks.size >= 2) {
        when {
          exactWeeks.all { it % 2 == 1 } -> 1
          exactWeeks.all { it % 2 == 0 } -> 2
          else -> 0
        }
      } else {
        when {
          weeksRaw.contains("单") && !weeksRaw.contains("双") -> 1
          weeksRaw.contains("双") && !weeksRaw.contains("单") -> 2
          else -> 0
        }
      }
      val startW = (exactWeeks.minOrNull() ?: 1).coerceIn(1, 25)
      val endW = (exactWeeks.maxOrNull() ?: 18).coerceIn(startW, 25)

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

      val titleParts = mutableListOf<String>()
      var hitPrevAnchor = false
      for (b in (idx - 1) downTo maxOf(0, idx - 5)) {
        val cand = merged[b]
        if (codeRegex.matches(cand)) continue
        if (anchorRegex.containsMatchIn(cand)) {
          hitPrevAnchor = true
          break
        }
        if (dayHeaderRegex.matches(cand) || rosterRegex.containsMatchIn(cand)) break
        if (cand.length >= 2) {
          titleParts.add(0, cand.replace(Regex("""^[★※•·\s]+"""), "").trim())
          val prevLooksLikeTitleStart = b > 0 &&
            !codeRegex.matches(merged[b - 1]) &&
            !anchorRegex.containsMatchIn(merged[b - 1]) &&
            !dayHeaderRegex.matches(merged[b - 1]) &&
            !rosterRegex.containsMatchIn(merged[b - 1]) &&
            (cand.contains("》") || Regex("""^\(?[ⅠⅡⅢⅣI1-4]""").containsMatchIn(cand) || merged[b - 1].contains("《"))
          if (!prevLooksLikeTitleStart) break
        }
      }
      val courseName = titleParts.joinToString("").trim().ifBlank {
        if (hitPrevAnchor) lastCourseName else ""
      }
      if (courseName.isBlank()) continue
      lastCourseName = courseName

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
        activeWeeks = exactWeeks,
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

    // 1. Check schedule-table/datum format (lessonList + scheduleList)
    val datumCourses = parseScheduleDatumElement(rootEl)
    if (datumCourses.isNotEmpty()) return datumCourses

    val activities = mutableListOf<JsonObject>()
    collectActivityObjects(rootEl, activities)
    if (activities.isEmpty()) return emptyList()

    val colorByName = linkedMapOf<String, Int>()
    return activities.mapNotNull { obj ->
      val rawName = extractJsonName(obj["courseName"] ?: obj["course"] ?: obj["lessonName"])
      val name = rawName
        .replace(Regex("""[\(（][A-Za-z]{2,}\d+[^\)）]*[\)）]$"""), "")
        .trim()
      if (name.isBlank()) return@mapNotNull null

      val weekday = obj["weekday"]?.jsonPrimitive?.intOrNull
        ?: obj["dayOfWeek"]?.jsonPrimitive?.intOrNull
        ?: return@mapNotNull null
      if (weekday !in 1..7) return@mapNotNull null

      val startUnit = obj["startUnit"]?.jsonPrimitive?.intOrNull
        ?: obj["startPeriod"]?.jsonPrimitive?.intOrNull
        ?: obj["startSection"]?.jsonPrimitive?.intOrNull
        ?: timeStringToPeriod(obj["startTime"]?.jsonPrimitive?.contentOrNull, isEnd = false)
        ?: return@mapNotNull null
      val endUnit = obj["endUnit"]?.jsonPrimitive?.intOrNull
        ?: obj["endPeriod"]?.jsonPrimitive?.intOrNull
        ?: obj["endSection"]?.jsonPrimitive?.intOrNull
        ?: timeStringToPeriod(obj["endTime"]?.jsonPrimitive?.contentOrNull, isEnd = true)
        ?: startUnit

      val weekIndexes = (obj["weekIndexes"] as? JsonArray)
        ?.mapNotNull { it.jsonPrimitive.intOrNull }
        ?.filter { it in 1..25 }
        ?.distinct()
        ?.sorted()
        .orEmpty()
      val weeksStr = (obj["weeksStr"] ?: obj["weekStr"])?.jsonPrimitive?.contentOrNull.orEmpty().trim()
      val exactWeeks = weekIndexes.ifEmpty { ZzuScheduleMeta.parseActiveWeeks(weeksStr) }
      val startW = (exactWeeks.minOrNull() ?: 1).coerceIn(1, 25)
      val endW = (exactWeeks.maxOrNull() ?: 18).coerceIn(startW, 25)
      val parity = if (exactWeeks.size >= 2) {
        when {
          exactWeeks.all { it % 2 == 1 } -> 1
          exactWeeks.all { it % 2 == 0 } -> 2
          else -> 0
        }
      } else 0

      val room = extractJsonName(obj["room"] ?: obj["roomName"] ?: obj["customPlace"] ?: obj["place"])
        .ifBlank { "主校区教学楼" }
      val teachers = (obj["teachers"] as? JsonArray)
        ?.map { extractJsonName(it) }
        ?.filter { it.isNotBlank() }
        ?.joinToString(",")
        ?: extractJsonName(obj["teacherName"] ?: obj["personName"])
      val credit = obj["credits"]?.jsonPrimitive?.doubleOrNull
        ?: obj["credit"]?.jsonPrimitive?.doubleOrNull
        ?: 3.0
      val colorIdx = colorByName.getOrPut(name) { colorByName.size % 6 }
      val weeksLabel = weeksStr.ifBlank { ZzuScheduleMeta.formatActiveWeeksLabel(exactWeeks) }

      CourseItem(
        id = UUID.randomUUID().toString(),
        name = name,
        location = room,
        teacher = teachers,
        dayOfWeek = weekday,
        startPeriod = startUnit.coerceIn(1, 10),
        endPeriod = endUnit.coerceIn(startUnit.coerceIn(1, 10), 10),
        startWeek = startW,
        endWeek = endW,
        weekParity = parity,
        weeksLabel = weeksLabel,
        activeWeeks = exactWeeks,
        credit = credit.coerceIn(0.25, 20.0),
        colorIndex = colorIdx,
      )
    }.distinctBy { "${it.name}|${it.dayOfWeek}|${it.startPeriod}-${it.endPeriod}|${it.weekSignature()}|${it.location}" }
  }

  private fun parseScheduleDatumElement(rootEl: JsonElement): List<CourseItem> {
    val container = findScheduleDatumObject(rootEl) ?: return emptyList()
    val scheduleList = container["scheduleList"] as? JsonArray ?: return emptyList()
    if (scheduleList.isEmpty()) return emptyList()

    val lessonMap = mutableMapOf<String, JsonObject>()
    (container["lessonList"] as? JsonArray)?.forEach { el ->
      val obj = el as? JsonObject ?: return@forEach
      val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@forEach
      lessonMap[id] = obj
    }

    data class GroupKey(
      val name: String,
      val day: Int,
      val startP: Int,
      val endP: Int,
      val room: String,
      val teacher: String,
      val credit: Double,
    )

    val grouped = linkedMapOf<GroupKey, MutableSet<Int>>()
    for (el in scheduleList) {
      val s = el as? JsonObject ?: continue
      val lessonId = s["lessonId"]?.jsonPrimitive?.contentOrNull
      val lesson = lessonId?.let { lessonMap[it] }
      val name = extractJsonName(
        s["courseName"] ?: lesson?.get("courseName") ?: lesson?.get("course") ?: s["lessonName"] ?: s["name"],
      ).trim()
      if (name.isBlank()) continue

      val weekday = s["weekday"]?.jsonPrimitive?.intOrNull
        ?: s["dayOfWeek"]?.jsonPrimitive?.intOrNull
        ?: continue
      if (weekday !in 1..7) continue

      val startP = s["startUnit"]?.jsonPrimitive?.intOrNull
        ?: s["startPeriod"]?.jsonPrimitive?.intOrNull
        ?: timeStringToPeriod(s["startTime"]?.jsonPrimitive?.contentOrNull, isEnd = false)
        ?: continue
      val periods = s["periods"]?.jsonPrimitive?.intOrNull ?: 0
      val endP = s["endUnit"]?.jsonPrimitive?.intOrNull
        ?: s["endPeriod"]?.jsonPrimitive?.intOrNull
        ?: timeStringToPeriod(s["endTime"]?.jsonPrimitive?.contentOrNull, isEnd = true)
        ?: if (periods > 1) startP + periods - 1 else startP

      val room = extractJsonName(s["room"] ?: s["roomName"] ?: s["customPlace"] ?: s["place"]).ifBlank { "主校区教学楼" }
      val teacher = extractJsonName(s["personName"] ?: s["teacherName"]).ifBlank {
        (lesson?.get("teachers") as? JsonArray)?.map { extractJsonName(it) }?.filter { it.isNotBlank() }?.joinToString(",").orEmpty()
      }
      val credit = lesson?.get("credits")?.jsonPrimitive?.doubleOrNull
        ?: lesson?.get("credit")?.jsonPrimitive?.doubleOrNull
        ?: s["credits"]?.jsonPrimitive?.doubleOrNull
        ?: 3.0

      val weeks = mutableListOf<Int>()
      s["weekIndex"]?.jsonPrimitive?.intOrNull?.takeIf { it in 1..25 }?.let { weeks.add(it) }
      (s["weekIndexes"] as? JsonArray)?.mapNotNull { it.jsonPrimitive.intOrNull }?.filter { it in 1..25 }?.let { weeks.addAll(it) }

      val key = GroupKey(
        name = name,
        day = weekday,
        startP = startP.coerceIn(1, 10),
        endP = endP.coerceIn(startP.coerceIn(1, 10), 10),
        room = room,
        teacher = teacher,
        credit = credit.coerceIn(0.25, 20.0),
      )
      grouped.getOrPut(key) { linkedSetOf() }.addAll(weeks)
    }

    val colorByName = linkedMapOf<String, Int>()
    return grouped.map { (k, weekSet) ->
      val sortedWeeks = weekSet.sorted()
      val startW = (sortedWeeks.minOrNull() ?: 1).coerceIn(1, 25)
      val endW = (sortedWeeks.maxOrNull() ?: 18).coerceIn(startW, 25)
      val parity = if (sortedWeeks.size >= 2) {
        when {
          sortedWeeks.all { it % 2 == 1 } -> 1
          sortedWeeks.all { it % 2 == 0 } -> 2
          else -> 0
        }
      } else 0
      CourseItem(
        id = UUID.randomUUID().toString(),
        name = k.name,
        location = k.room,
        teacher = k.teacher,
        dayOfWeek = k.day,
        startPeriod = k.startP,
        endPeriod = k.endP,
        startWeek = startW,
        endWeek = endW,
        weekParity = parity,
        weeksLabel = ZzuScheduleMeta.formatActiveWeeksLabel(sortedWeeks),
        activeWeeks = sortedWeeks,
        credit = k.credit,
        colorIndex = colorByName.getOrPut(k.name) { colorByName.size % 6 },
      )
    }
  }

  private fun findScheduleDatumObject(el: JsonElement): JsonObject? = when (el) {
    is JsonObject -> {
      if (el["scheduleList"] is JsonArray) el
      else el.values.firstNotNullOfOrNull { child ->
        if (child is JsonObject || child is JsonArray) findScheduleDatumObject(child) else null
      }
    }
    is JsonArray -> el.firstNotNullOfOrNull { findScheduleDatumObject(it) }
    else -> null
  }

  private fun timeStringToPeriod(raw: String?, isEnd: Boolean): Int? {
    val hhmm = raw?.replace(":", "")?.trim()?.toIntOrNull() ?: return null
    if (hhmm < 700) return null
    val ref = if (isEnd) {
      intArrayOf(850, 950, 1100, 1200, 1450, 1550, 1700, 1800, 1950, 2050)
    } else {
      intArrayOf(800, 900, 1010, 1110, 1400, 1500, 1610, 1710, 1900, 2000)
    }
    var best = 1
    var bestDiff = Int.MAX_VALUE
    for (i in ref.indices) {
      val d = kotlin.math.abs(hhmm - ref[i])
      if (d < bestDiff) {
        bestDiff = d
        best = i + 1
      }
    }
    return if (bestDiff <= 45) best else null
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
      val detectedSemMatch = SEMESTER_EXTRACT_REGEX.find(line)
      val detectedSemester = detectedSemMatch?.value?.let(::normalizeSemesterLabel).orEmpty()
      val lineWithoutSem = if (detectedSemMatch != null) {
        line.removeRange(detectedSemMatch.range)
      } else {
        line
      }
      val tokens = lineWithoutSem.split(Regex("[\\t,，|]+|\\s{2,}")).map { it.trim() }.filter { it.isNotBlank() }
        .ifEmpty { lineWithoutSem.split(Regex("\\s+")).filter { it.isNotBlank() } }
      if (tokens.size < 2) continue

      val excludedNameTokens = setOf(
        "必修", "选修", "公选", "公共选修", "任选", "任意选修", "通识选修", "校级选修", "限选",
        "考查", "考试", "正常", "初修", "重修",
        "优", "优秀", "良", "良好", "中", "中等", "及格", "不及格", "合格", "不合格",
        "通过", "不通过", "缺考", "缓考", "总计", "合计", "无", "不计绩点", "无绩点",
      )
      val name = tokens.firstOrNull { token ->
        token.any { it in '\u4e00'..'\u9fff' } &&
          token !in excludedNameTokens &&
          !token.endsWith("学期")
      } ?: tokens.firstOrNull { it.any(Char::isLetter) && it.length >= 2 } ?: continue

      val afterName = tokens.dropWhile { it != name }.drop(1)
      val searchPool = if (afterName.isNotEmpty()) afterName else tokens.filterNot { it == name }

      val electiveNoGpaRegex = Regex("""(公选|公共选修|任选|任意选修|通识选修|校级选修|全校选修|不计绩点|无绩点)""")
      val hasElectiveNoGpaTag = electiveNoGpaRegex.containsMatchIn(line)
      var hasExplicitNoGpaMarker = false
      var trailingZeroGpa = false
      var trailingPositiveGpa: Double? = null

      var credit: Double? = null
      var score: Int? = null
      var sawExplicitZero = false

      for (tok in searchPool) {
        if (tok == "-" || tok == "--" || tok == "/" || tok == "无" || tok.contains("不计绩点") || tok.contains("无绩点")) {
          hasExplicitNoGpaMarker = true
          continue
        }
        val gradeWordScore = textGradeToScore(tok)
        if (gradeWordScore != null && score == null) {
          score = gradeWordScore
          continue
        }
        val num = tok.toDoubleOrNull() ?: continue
        if (credit == null && num in 0.25..20.0) {
          credit = num
        } else if (score == null && num in 10.0..100.0) {
          score = num.toInt()
        } else if (score != null && num in 0.0..5.0) {
          if (num == 0.0) trailingZeroGpa = true else if (trailingPositiveGpa == null) trailingPositiveGpa = num
        } else if (num == 0.0) {
          sawExplicitZero = true
        }
      }
      if (score == null && sawExplicitZero) {
        score = 0
      }

      if (score != null) {
        val countInGpa = when {
          trailingPositiveGpa != null -> true
          hasExplicitNoGpaMarker -> false
          trailingZeroGpa && score >= 60 -> false
          hasElectiveNoGpaTag -> false
          else -> true
        }
        out += GpaCourse(
          id = UUID.randomUUID().toString(),
          name = name,
          credit = (credit ?: 2.0).coerceIn(0.25, 20.0),
          score = score.coerceIn(0, 100),
          isLocked = true,
          countInGpa = countInGpa,
          officialGradePoint = if (countInGpa) trailingPositiveGpa else null,
          semester = detectedSemester,
        )
      }
    }
    return out.distinctBy { "${it.semester}|${it.name}|${it.credit}|${it.score}" }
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
      val activeWeeks: List<Int>,
    )

    var curName = ""
    var curLoc = ""
    var curTeacher = ""
    var curStartW = 1
    var curEndW = 18
    var curActiveWeeks = emptyList<Int>()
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
        curActiveWeeks = bits.mapIndexedNotNull { i, ch -> if (i in 1..25 && ch == '1') i else null }
        val firstOne = bits.indexOf('1')
        val lastOne = bits.lastIndexOf('1')
        curStartW = if (firstOne > 0) firstOne else 1
        curEndW = if (lastOne > 0) lastOne.coerceAtMost(25) else 18
      } else if (curName.isNotBlank() && line.contains("unitCount")) {
        val idxM = indexRegex.find(line) ?: continue
        val day = (idxM.groupValues[1].toIntOrNull() ?: 0) + 1
        val period = (idxM.groupValues[2].toIntOrNull() ?: 0) + 1
        val key = "$curName|$curLoc|$day|${curActiveWeeks.joinToString(",")}"
        val existing = map[key]
        if (existing == null) {
          map[key] = Acc(curName, curLoc, curTeacher, day, period, period, curStartW, curEndW, curActiveWeeks)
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
        startWeek = a.startW.coerceIn(1, 25),
        endWeek = a.endW.coerceIn(a.startW.coerceIn(1, 25), 25),
        weeksLabel = ZzuScheduleMeta.formatActiveWeeksLabel(a.activeWeeks),
        activeWeeks = a.activeWeeks,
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

  private fun textGradeToScore(text: String): Int? {
    val t = text.trim()
    if (t.isEmpty()) return null
    return when {
      // 先判负向等级，防止 "不及格"/"不合格"/"不通过" 被正向分支误匹配
      t.contains("不及格") || t.contains("不合格") || t.contains("不通过") ||
        t.contains("缺考") || t.contains("作弊") ||
        t.equals("E", true) || t.equals("F", true) -> 0
      t == "优" || t.contains("优秀") || t.equals("A", true) || t.equals("A+", true) || t.equals("A-", true) -> 95
      t == "良" || t.contains("良好") || t.equals("B", true) || t.equals("B+", true) || t.equals("B-", true) -> 85
      t.contains("通过") || t.equals("P", true) || t.equals("Pass", true) || t.equals("Passed", true) -> 80
      t == "中" || t.contains("中等") || t.equals("C", true) || t.equals("C+", true) || t.equals("C-", true) -> 75
      t.contains("及格") || t.contains("合格") || t.equals("D", true) -> 65
      else -> null
    }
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

  /**
   * 注入在教务系统「我的考试 / 考试安排」页面的提取脚本：
   * 支持标准 HTML 表格、ElementUI/AntDesign 表格与卡片列表。
   */
  val EXAM_EXTRACT_JS: String = """
    (function() {
      try {
        function collectDocs(doc, out) {
          if (!doc || out.indexOf(doc) !== -1) return;
          out.push(doc);
          var iframes = doc.querySelectorAll('iframe, frame');
          for (var i = 0; i < iframes.length; i++) {
            try {
              var inner = iframes[i].contentDocument || (iframes[i].contentWindow && iframes[i].contentWindow.document);
              if (inner) collectDocs(inner, out);
            } catch (e) {}
          }
        }
        var docs = [];
        collectDocs(document, docs);
        var results = [];
        var seen = {};
        var dateRe = /(20\d{2})[\-\/\.年](\d{1,2})[\-\/\.月](\d{1,2})日?/;
        var timeRe = /(\d{1,2}[:：]\d{2})\s*[\-~—至到]+\s*(\d{1,2}[:：]\d{2})/;
        var seatRe = /(?:座位号?|座号|座次)\s*[:：]?\s*([A-Za-z0-9\-]+号?)/;

        function pad2(n) { return (n < 10 ? '0' : '') + n; }
        function normDate(m) { return m[1] + '-' + pad2(parseInt(m[2], 10)) + '-' + pad2(parseInt(m[3], 10)); }
        function normTime(s) {
          var p = s.replace('：', ':').split(':');
          return pad2(parseInt(p[0], 10)) + ':' + pad2(parseInt(p[1], 10));
        }
        function pushExam(courseName, dateIso, startTime, endTime, location, seatNumber, note) {
          var name = (courseName || '').replace(/\s+/g, ' ').trim();
          if (!name || !dateIso || !startTime) return;
          var key = name + '|' + dateIso + '|' + startTime;
          if (seen[key]) return;
          seen[key] = true;
          results.push({
            courseName: name,
            dateIso: dateIso,
            startTime: startTime,
            endTime: endTime || startTime,
            location: (location || '').replace(/\s+/g, ' ').trim(),
            seatNumber: (seatNumber || '').replace(/\s+/g, ' ').trim(),
            note: (note || '').replace(/\s+/g, ' ').trim()
          });
        }

        for (var d = 0; d < docs.length; d++) {
          var doc = docs[d];
          var tables = doc.querySelectorAll('table');
          for (var t = 0; t < tables.length; t++) {
            var rows = tables[t].querySelectorAll('tr');
            if (rows.length < 2) continue;
            var colName = -1, colTime = -1, colLoc = -1, colSeat = -1, colNote = -1;
            var headerCells = rows[0].querySelectorAll('th, td');
            for (var c = 0; c < headerCells.length; c++) {
              var h = (headerCells[c].innerText || '').trim();
              if (colName < 0 && /(课程名|科目|考试课程|课程名称)/.test(h)) colName = c;
              else if (colTime < 0 && /(考试时间|时间|日期)/.test(h)) colTime = c;
              else if (colLoc < 0 && /(考场|地点|教室)/.test(h)) colLoc = c;
              else if (colSeat < 0 && /(座位|座号|座次)/.test(h)) colSeat = c;
              else if (colNote < 0 && /(备注|考试类型|方式)/.test(h)) colNote = c;
            }
            for (var r = 1; r < rows.length; r++) {
              var cells = rows[r].querySelectorAll('td');
              if (cells.length < 2) continue;
              var texts = [];
              for (var k = 0; k < cells.length; k++) texts.push((cells[k].innerText || '').trim());
              var joined = texts.join(' ');
              var dm = joined.match(dateRe);
              var tm = joined.match(timeRe);
              if (!dm || !tm) continue;
              var nameVal = (colName >= 0 && texts[colName]) ? texts[colName] : texts.find(function(x) {
                return x.length >= 2 && !dateRe.test(x) && !timeRe.test(x) && !/^\d+$/.test(x);
              });
              var locVal = (colLoc >= 0 && texts[colLoc]) ? texts[colLoc] : '';
              var seatVal = (colSeat >= 0 && texts[colSeat]) ? texts[colSeat] : '';
              if (!seatVal) {
                var sm = joined.match(seatRe);
                if (sm) seatVal = sm[1];
              }
              var noteVal = (colNote >= 0 && texts[colNote]) ? texts[colNote] : '';
              pushExam(nameVal, normDate(dm), normTime(tm[1]), normTime(tm[2]), locVal, seatVal, noteVal);
            }
          }

          if (results.length === 0) {
            var cards = doc.querySelectorAll('.el-card, .ant-card, [class*="exam"], li');
            for (var i = 0; i < cards.length; i++) {
              var txt = (cards[i].innerText || '').trim();
              if (txt.length < 10 || txt.length > 400) continue;
              var cdm = txt.match(dateRe);
              var ctm = txt.match(timeRe);
              if (!cdm || !ctm) continue;
              var lines = txt.split(/\r?\n/).map(function(x) { return x.trim(); }).filter(Boolean);
              var cname = lines.find(function(x) { return x.length >= 2 && !dateRe.test(x) && !timeRe.test(x) && !/^(考试|考场|座位)/.test(x); }) || '';
              var cseat = '';
              var csm = txt.match(seatRe);
              if (csm) cseat = csm[1];
              var cloc = lines.find(function(x) { return /(教学楼|核|楼|室|场|馆|\d-\d{3})/.test(x) && x !== cname; }) || '';
              pushExam(cname, normDate(cdm), normTime(ctm[1]), normTime(ctm[2]), cloc, cseat, '');
            }
          }
        }
        return JSON.stringify(results);
      } catch (e) {
        return '[]';
      }
    })();
  """.trimIndent()

  fun parseExtractedExamsJson(rawJsResult: String): List<ExamItem> {
    val unquoted = unquoteJsJson(rawJsResult)
    if (unquoted.isBlank() || unquoted == "null" || unquoted == "[]") return emptyList()
    val rawList = runCatching {
      json.decodeFromString<List<RawExtractedExam>>(unquoted)
    }.getOrElse { emptyList() }
    return rawList.mapNotNull { raw ->
      val name = raw.courseName.trim()
      val date = normalizeExamDate(raw.dateIso) ?: return@mapNotNull null
      val start = normalizeExamTime(raw.startTime) ?: return@mapNotNull null
      val end = normalizeExamTime(raw.endTime) ?: start
      if (name.isBlank()) return@mapNotNull null
      ExamItem(
        id = "exam_${UUID.randomUUID().toString().take(8)}",
        courseName = name,
        dateIso = date,
        startTime = start,
        endTime = end,
        location = raw.location.trim(),
        seatNumber = raw.seatNumber.trim(),
        note = raw.note.trim(),
      )
    }.distinctBy { "${it.courseName}|${it.dateIso}|${it.startTime}" }
      .sortedWith(compareBy({ it.dateIso }, { it.startTime }))
  }

  /**
   * 解析粘贴的考试安排文本或 HTML（支持教务系统表格复制、豫见郑大文本、班级群通知）。
   */
  fun parseExamsFromTextOrHtml(rawText: String): List<ExamItem> {
    val cleaned = if (rawText.contains("<tr", ignoreCase = true) || rawText.contains("<td", ignoreCase = true)) {
      stripHtmlTableToLines(rawText)
    } else {
      rawText
    }
    val dateRegex = Regex("""(20\d{2})[-/.年](\d{1,2})[-/.月](\d{1,2})日?""")
    val timeRegex = Regex("""(\d{1,2}[:：]\d{2})\s*[-~—至到]+\s*(\d{1,2}[:：]\d{2})""")
    val seatExplicitRegex = Regex("""(?:座位号?|座号|座次)\s*[:：]?\s*([A-Za-z0-9\-]+号?)""")
    val trailingSeatRegex = Regex("""(?<![-\d:])(\d{1,3}号)(?!\d)""")

    val results = mutableListOf<ExamItem>()
    for (rawLine in cleaned.lines()) {
      val line = rawLine.trim()
      if (line.length < 8) continue
      val dm = dateRegex.find(line) ?: continue
      val tm = timeRegex.find(line) ?: continue

      val year = dm.groupValues[1].toIntOrNull() ?: continue
      val month = dm.groupValues[2].toIntOrNull() ?: continue
      val day = dm.groupValues[3].toIntOrNull() ?: continue
      val dateIso = runCatching { LocalDate.of(year, month, day).toString() }.getOrNull() ?: continue
      val startTime = normalizeExamTime(tm.groupValues[1]) ?: continue
      val endTime = normalizeExamTime(tm.groupValues[2]) ?: continue

      val seatMatch = seatExplicitRegex.find(line) ?: trailingSeatRegex.find(line)
      val seatNumber = seatMatch?.groupValues?.getOrNull(1)?.trim().orEmpty()

      // Split columns by tab/pipe/2+ spaces or single space fallback
      val tokens = line.split(Regex("""[\t|｜]+|\s{2,}"""))
        .map { it.trim() }
        .filter { it.isNotBlank() }

      val candidateTokens = if (tokens.size >= 2) {
        tokens
      } else {
        line.split(Regex("""\s+""")).map { it.trim() }.filter { it.isNotBlank() }
      }

      val courseName = candidateTokens.firstOrNull { tok ->
        tok.length >= 2 &&
          !dateRegex.containsMatchIn(tok) &&
          !timeRegex.containsMatchIn(tok) &&
          !seatExplicitRegex.matches(tok) &&
          !trailingSeatRegex.matches(tok) &&
          !Regex("""^\d+$""").matches(tok) &&
          !tok.matches(Regex("""^(第\d+周|周[一二三四五六日天]|闭卷|开卷|机考|笔试)$"""))
      }?.trim() ?: continue

      val remaining = candidateTokens.filter { tok ->
        tok != courseName &&
          !dateRegex.containsMatchIn(tok) &&
          !timeRegex.containsMatchIn(tok) &&
          (seatNumber.isBlank() || (!tok.contains(seatNumber) && !seatExplicitRegex.matches(tok)))
      }

      val noteKeywords = listOf("闭卷", "开卷", "机考", "笔试", "口试", "携带", "证件", "计算器")
      val noteParts = remaining.filter { tok -> noteKeywords.any { tok.contains(it) } }
      val locParts = remaining.filterNot { it in noteParts }
        .filterNot { Regex("""^(第\d+周|周[一二三四五六日天]|\d+)$""").matches(it) }

      results += ExamItem(
        id = "exam_${UUID.randomUUID().toString().take(8)}",
        courseName = courseName,
        dateIso = dateIso,
        startTime = startTime,
        endTime = endTime,
        location = locParts.joinToString(" "),
        seatNumber = seatNumber,
        note = noteParts.joinToString(" · "),
      )
    }
    return results
      .distinctBy { "${it.courseName}|${it.dateIso}|${it.startTime}" }
      .sortedWith(compareBy({ it.dateIso }, { it.startTime }))
  }

  private fun normalizeExamDate(raw: String): String? {
    val m = Regex("""(20\d{2})[-/.年](\d{1,2})[-/.月](\d{1,2})日?""").find(raw.trim()) ?: return null
    val y = m.groupValues[1].toIntOrNull() ?: return null
    val mo = m.groupValues[2].toIntOrNull() ?: return null
    val d = m.groupValues[3].toIntOrNull() ?: return null
    return runCatching { LocalDate.of(y, mo, d).toString() }.getOrNull()
  }

  private fun normalizeExamTime(raw: String): String? {
    val m = Regex("""(\d{1,2})[:：](\d{2})""").find(raw.trim()) ?: return null
    val h = m.groupValues[1].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
    val min = m.groupValues[2].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
    return "%02d:%02d".format(h, min)
  }
}

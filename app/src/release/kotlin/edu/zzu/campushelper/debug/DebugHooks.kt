package edu.zzu.campushelper.debug

import edu.zzu.campushelper.model.CampusDataState
import java.time.LocalDate

object DebugHooks {
  fun buildDemoStateOrNull(today: LocalDate = LocalDate.now()): CampusDataState? = null
}

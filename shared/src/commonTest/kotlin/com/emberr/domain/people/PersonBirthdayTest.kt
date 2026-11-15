package com.emberr.domain.people

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PersonBirthdayTest {

    @Test
    fun aBirthdayWithoutAYearGivesMonthAndDayOnly() {
        assertEquals(PersonBirthday(month = 2, day = 29, year = null), readPersonBirthday("--02-29"))
        assertNull(readPersonBirthday("--02-30"))
    }
}

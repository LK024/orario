package io.github.lk024.orario.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

/** docs/foglio-esempio.csv è l'esempio linkato nel README: deve restare leggibile dalle app. */
class ExampleSheetTest {

    private val schedule = ScheduleParser.parse(File("../../docs/foglio-esempio.csv").readText())

    @Test
    fun daysAndCells() {
        assertEquals(listOf("Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì"), schedule.days.map { it.name })
        assertEquals(Lesson("3C", "Lab 1", "Rossi"), schedule.days[0].lessons[3])
        assertNull(schedule.days[0].lessons[2])
    }

    @Test
    fun fridayHasLunchAndEightHours() {
        val friday = schedule.days[4]
        assertEquals(8, friday.config.totalHours)
        assertEquals(8 * 60, friday.config.start)
        // Intervallo di 15 minuti dopo la 3ª e pranzo di 40 dopo la 6ª: si finisce alle 15:45
        assertEquals(15 * 60 + 45, friday.timeline().last().end)
    }
}

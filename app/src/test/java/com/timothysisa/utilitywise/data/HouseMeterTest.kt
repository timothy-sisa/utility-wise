package com.timothysisa.utilitywise.data

import com.timothysisa.utilitywise.model.Bill
import com.timothysisa.utilitywise.model.Reading
import com.timothysisa.utilitywise.model.UtilityType.ELECTRICITY
import com.timothysisa.utilitywise.model.UtilityType.GAS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class HouseMeterTest {

    // Same sample data as UtilityRepositoryTest (house 1), plus two readings for house 2.
    @Before
    fun setUp() {
        loadSampleReadings()
        UtilityRepository.addReading(Reading(10, ELECTRICITY, 100.0, LocalDate.of(2026, 11, 1), 0.2, houseId = 2))
        UtilityRepository.addReading(Reading(11, ELECTRICITY, 150.0, LocalDate.of(2026, 11, 15), 0.2, houseId = 2))
    }

    @Test
    fun `each house keeps its own previous reading, units and cost`() {
        val date = LocalDate.of(2026, 11, 20)

        assertEquals(6L, UtilityRepository.previousReading(ELECTRICITY, date, houseId = 1)?.id)
        assertEquals(11L, UtilityRepository.previousReading(ELECTRICITY, date, houseId = 2)?.id)
        assertEquals(50.0, UtilityRepository.unitsUsed(UtilityRepository.getReadingById(11)!!), 0.0)
        assertEquals(10.0, UtilityRepository.costOf(UtilityRepository.getReadingById(11)!!), 0.001)
        // The same type in another house does not match.
        assertEquals(0.0, UtilityRepository.unitsUsed(UtilityRepository.getReadingById(10)!!), 0.0)
    }

    @Test
    fun `editing a reading keeps its house`() {
        UtilityRepository.updateReading(UtilityRepository.getReadingById(11)!!.copy(value = 170.0))

        assertEquals(2L, UtilityRepository.getReadingById(11)?.houseId)
        assertEquals(70.0, UtilityRepository.unitsUsed(UtilityRepository.getReadingById(11)!!), 0.0)
    }

    @Test
    fun `deleting a reading changes the next reading's units`() {
        val next = UtilityRepository.getReadingById(5)!!
        assertEquals(127.0, UtilityRepository.unitsUsed(next), 0.0) // 23845 - 23718

        UtilityRepository.deleteReading(4)

        assertEquals(239.0, UtilityRepository.unitsUsed(next), 0.0) // 23845 - 23606
    }

    @Test
    fun `a bill split needs at least one housemate`() {
        val id = UtilityRepository.nextBillId()
        UtilityRepository.addBill(Bill(id, GAS, 10.0, "May", LocalDate.of(2026, 5, 1), false, setOf(1L), houseId = 1))

        assertThrows(IllegalArgumentException::class.java) { UtilityRepository.setBillSharedWith(id, emptySet()) }
        assertEquals(setOf(1L), UtilityRepository.getBillById(id)?.sharedWith)
    }
}

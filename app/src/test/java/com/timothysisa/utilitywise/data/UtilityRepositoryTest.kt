package com.timothysisa.utilitywise.data

import com.timothysisa.utilitywise.model.Bill
import com.timothysisa.utilitywise.model.Reading
import com.timothysisa.utilitywise.model.UtilityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

/** Fills the repository with sample readings. Tests give it no database, so only these exist. */
internal fun loadSampleReadings() {
    fun reading(id: Long, type: UtilityType, value: Double, date: String) =
        Reading(id, type, value, LocalDate.parse(date), if (type == UtilityType.GAS) 0.13 else 0.35, houseId = 1)
    UtilityRepository.mutableReadings.clear()
    UtilityRepository.mutableReadings.addAll(listOf(
        reading(1, UtilityType.ELECTRICITY, 23309.0, "2026-08-31"),
        reading(2, UtilityType.ELECTRICITY, 23452.0, "2026-09-14"),
        reading(3, UtilityType.ELECTRICITY, 23606.0, "2026-09-30"),
        reading(4, UtilityType.ELECTRICITY, 23718.0, "2026-10-14"),
        reading(5, UtilityType.ELECTRICITY, 23845.0, "2026-10-28"),
        reading(6, UtilityType.ELECTRICITY, 23936.0, "2026-10-31"),
        reading(7, UtilityType.GAS, 11200.0, "2026-08-31"),
        reading(8, UtilityType.GAS, 11815.0, "2026-09-25"),
        reading(9, UtilityType.GAS, 12520.0, "2026-10-25")
    ))
}

class UtilityRepositoryTest {

    @Before
    fun setUp() = loadSampleReadings()

    @Test
    fun `deleting a reading removes only that reading`() {
        UtilityRepository.deleteReading(4)

        assertNull(UtilityRepository.getReadingById(4))
        assertEquals(8, UtilityRepository.readings.size)
    }

    @Test
    fun `a bill can be updated and deleted`() {
        val id = UtilityRepository.nextBillId()
        val bill = Bill(id, UtilityType.GAS, 10.0, "May", LocalDate.of(2026, 5, 1), false, setOf(1L), houseId = 1)
        UtilityRepository.addBill(bill)

        UtilityRepository.updateBill(bill.copy(amount = 20.0))
        assertEquals(20.0, UtilityRepository.getBillById(id)?.amount)

        UtilityRepository.deleteBill(id)
        assertNull(UtilityRepository.getBillById(id))
    }

    @Test
    fun `readings from another house are ignored`() {
        val cork = Reading(10, UtilityType.GAS, 50.0, LocalDate.of(2026, 11, 1), 0.12, houseId = 2)
        UtilityRepository.addReading(cork)

        assertNull(UtilityRepository.previousReading(UtilityType.GAS, cork.date, houseId = 2, excludingId = 10))
        assertEquals(0.0, UtilityRepository.unitsUsed(cork), 0.0)
        assertEquals(0.13, UtilityRepository.latestTariff(UtilityType.GAS, houseId = 1))
    }

    @Test
    fun `previous reading is the newest one on or before the date`() {
        val previous = UtilityRepository.previousReading(UtilityType.ELECTRICITY, LocalDate.of(2026, 11, 3), houseId = 1)

        assertEquals(6L, previous?.id)
    }

    @Test
    fun `previous reading skips the reading being edited`() {
        val previous = UtilityRepository.previousReading(
            type = UtilityType.ELECTRICITY,
            date = LocalDate.of(2026, 10, 14),
            houseId = 1,
            excludingId = 4
        )

        assertEquals(3L, previous?.id)
    }

    @Test
    fun `next reading is the oldest one after the date`() {
        val next = UtilityRepository.nextReading(
            type = UtilityType.ELECTRICITY,
            date = LocalDate.of(2026, 10, 14),
            houseId = 1,
            excludingId = 4
        )

        assertEquals(5L, next?.id)
    }

    @Test
    fun `newest reading has no next reading`() {
        assertNull(UtilityRepository.nextReading(UtilityType.GAS, LocalDate.of(2026, 10, 25), houseId = 1, excludingId = 9))
    }

    @Test
    fun `oldest reading has no previous reading`() {
        assertNull(UtilityRepository.previousReading(UtilityType.GAS, LocalDate.of(2026, 8, 31), houseId = 1, excludingId = 7))
    }

    @Test
    fun `latest tariff comes from the newest reading of the type`() {
        assertEquals(0.13, UtilityRepository.latestTariff(UtilityType.GAS, houseId = 1))
    }

    @Test
    fun `utility without readings has no latest tariff`() {
        assertNull(UtilityRepository.latestTariff(UtilityType.BROADBAND, houseId = 1))
    }
}

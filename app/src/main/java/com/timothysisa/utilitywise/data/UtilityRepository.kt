package com.timothysisa.utilitywise.data

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import com.timothysisa.utilitywise.data.db.AppDatabase
import com.timothysisa.utilitywise.data.db.BillEntity
import com.timothysisa.utilitywise.data.db.HouseEntity
import com.timothysisa.utilitywise.data.db.ReadingEntity
import com.timothysisa.utilitywise.data.db.SplitEntity
import com.timothysisa.utilitywise.data.db.TariffEntity
import com.timothysisa.utilitywise.model.Bill
import com.timothysisa.utilitywise.model.House
import com.timothysisa.utilitywise.model.Housemate
import com.timothysisa.utilitywise.model.Reading
import com.timothysisa.utilitywise.model.UtilityType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

object UtilityRepository {

    const val BROADBAND_MONTHLY_CHARGE = 50.0

    // Null until init, so unit tests can fill the lists without a database.
    private var database: AppDatabase? = null

    // One thread for writes, so they reach the database in the order they were made.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    /** Connects the repository to the database and keeps the lists below in step with it. */
    fun init(context: Context) {
        val db = AppDatabase.getInstance(context).also { database = it }
        db.readingDao().getAll().map { it.map(ReadingEntity::toModel) }.into(mutableReadings)
        db.housemateDao().getAll().map { it.map { h -> Housemate(h.id, h.name) } }.into(mutableHousemates)
        db.billDao().getAll().combine(db.splitDao().getAll()) { bills, splits -> bills.map { it.toModel(splits) } }
            .into(mutableBills)
        db.houseDao().getAll().combine(db.tariffDao().getAll()) { houses, tariffs -> houses.map { it.toModel(tariffs) } }
            .into(mutableHouses)
    }

    // Copies each new database result into a state list on the main thread.
    private fun <T> Flow<List<T>>.into(list: MutableList<T>) =
        scope.launch(Dispatchers.Main) { collect { list.clear(); list.addAll(it) } }

    // Runs a database write in the background. Does nothing before init.
    private fun write(block: suspend AppDatabase.() -> Unit) {
        val db = database ?: return
        scope.launch { db.block() }
    }

    // A meter only counts up, so on the same date the higher value was read later. The id
    // breaks exact ties so that two equal readings never both count as each other's previous.
    private val chronologicalOrder = compareBy<Reading>({ it.date }, { it.value }, { it.id })

    // Snapshot state lists let any composable that reads them recompose on change.
    internal val mutableReadings = mutableStateListOf<Reading>()

    private val mutableHousemates = mutableStateListOf<Housemate>()

    private val mutableBills = mutableStateListOf<Bill>()

    private val mutableHouses = mutableStateListOf<House>()

    val readings: List<Reading> = mutableReadings

    val bills: List<Bill> = mutableBills

    val housemates: List<Housemate> = mutableHousemates

    val houses: List<House> = mutableHouses

    /** Returns the reading with the given [id], or null if there is none. */
    fun getReadingById(id: Long): Reading? = mutableReadings.firstOrNull { it.id == id }

    /** Stores a new [reading]. Use [nextReadingId] to give it a unique id. */
    fun addReading(reading: Reading) {
        mutableReadings.add(reading)
        write { readingDao().insert(reading.toEntity()) }
    }

    /**
     * Replaces the stored reading that has the same id as [reading].
     *
     * @throws IllegalArgumentException if no reading with that id exists.
     */
    fun updateReading(reading: Reading) {
        val index = mutableReadings.indexOfFirst { it.id == reading.id }
        require(index >= 0) { "No reading with id ${reading.id}" }
        mutableReadings[index] = reading
        write { readingDao().update(reading.toEntity()) }
    }

    /** Removes the reading with the given [id]. Does nothing if there is none. */
    fun deleteReading(id: Long) {
        val reading = getReadingById(id) ?: return
        mutableReadings.remove(reading)
        write { readingDao().delete(reading.toEntity()) }
    }

    /** Returns an id that no stored reading uses yet. */
    fun nextReadingId(): Long = (mutableReadings.maxOfOrNull { it.id } ?: 0L) + 1

    /**
     * Returns the units consumed since the previous reading of the same utility type.
     *
     * The earliest reading of a type is the baseline the others are measured from,
     * so it returns 0.
     */
    fun unitsUsed(reading: Reading): Double {
        val previousReading = readingsOf(reading.type, reading.houseId, excludingId = reading.id)
            .filter { chronologicalOrder.compare(it, reading) < 0 }
            .maxWithOrNull(chronologicalOrder)
            ?: return 0.0
        return reading.value - previousReading.value
    }

    /**
     * Returns the newest reading of [type] in one house taken on or before [date], or null if there is
     * none. Pass the id of a reading being edited as [excludingId] so it is not compared
     * with itself.
     */
    fun previousReading(type: UtilityType, date: LocalDate, houseId: Long, excludingId: Long? = null): Reading? =
        readingsOf(type, houseId, excludingId)
            .filter { it.date <= date }
            .maxWithOrNull(chronologicalOrder)

    /**
     * Returns the oldest reading of [type] taken after [date], or null if there is none.
     * Pass the id of a reading being edited as [excludingId] so it is not compared with
     * itself.
     */
    fun nextReading(type: UtilityType, date: LocalDate, houseId: Long, excludingId: Long? = null): Reading? =
        readingsOf(type, houseId, excludingId)
            .filter { it.date > date }
            .minWithOrNull(chronologicalOrder)

    /** Returns the tariff of the newest reading of [type] in one house, or null. */
    fun latestTariff(type: UtilityType, houseId: Long): Double? =
        readingsOf(type, houseId).maxWithOrNull(chronologicalOrder)?.tariff

    /** Returns the cost in euro of the units consumed up to [reading], at its tariff. */
    fun costOf(reading: Reading): Double = unitsUsed(reading) * reading.tariff

    /**
     * Returns the total cost in euro of every utility for [yearMonth]: the cost of
     * all readings dated in that month plus the fixed broadband charge.
     */
    fun monthlyTotal(yearMonth: YearMonth): Double =
        UtilityType.entries.sumOf { monthlyTotalFor(it, yearMonth) }

    /**
     * Returns the cost in euro of one utility [type] for [yearMonth]. Utilities
     * without a meter are charged a fixed monthly amount.
     */
    fun monthlyTotalFor(type: UtilityType, yearMonth: YearMonth): Double =
        if (type.hasMeter) {
            readingsIn(type, yearMonth).sumOf { costOf(it) }
        } else {
            BROADBAND_MONTHLY_CHARGE
        }

    /** Returns the units of [type] consumed by readings dated in [yearMonth]. */
    fun unitsFor(type: UtilityType, yearMonth: YearMonth): Double =
        readingsIn(type, yearMonth).sumOf { unitsUsed(it) }

    /** Returns the total in euro of every bill that has not been paid yet. */
    fun unpaidBillsTotal(): Double = mutableBills.filterNot { it.isPaid }.sumOf { it.amount }

    /** Returns the bill with the given [id], or null if there is none. */
    fun getBillById(id: Long): Bill? = mutableBills.firstOrNull { it.id == id }

    /** Stores a new [bill]. Use [nextBillId] to give it a unique id. */
    fun addBill(bill: Bill) {
        mutableBills.add(bill)
        write { billDao().insert(bill.toEntity()); splitDao().replaceForBill(bill.id, bill.splits()) }
    }

    /** Replaces the stored bill that has the same id as [bill]. */
    fun updateBill(bill: Bill) = replaceBill(bill.id) { bill }

    /** Removes the bill with [id]. The database removes its splits too. */
    fun deleteBill(id: Long) {
        val bill = getBillById(id) ?: return
        mutableBills.remove(bill)
        write { billDao().delete(bill.toEntity()) }
    }

    /** Returns an id that no stored bill uses yet. */
    fun nextBillId(): Long = (mutableBills.maxOfOrNull { it.id } ?: 0L) + 1

    /** Sets whether the bill with [id] is paid. */
    fun setBillPaid(id: Long, isPaid: Boolean) {
        replaceBill(id) { it.copy(isPaid = isPaid) }
    }

    /** Replaces the housemate ids sharing the bill with [id]. */
    fun setBillSharedWith(id: Long, housemateIds: Set<Long>) {
        require(housemateIds.isNotEmpty()) { "A bill must be shared with at least one housemate." }
        replaceBill(id) { it.copy(sharedWith = housemateIds.toSet()) }
    }

    /** Returns the unpaid bill due first, or null when every bill has been paid. */
    fun nextUnpaidBill(): Bill? =
        mutableBills.filterNot { it.isPaid }.minByOrNull { it.dueDate }

    /**
     * Returns all bills except the one with [shownId], with unpaid bills before paid bills and each
     * group ordered by due date.
     */
    fun upcomingBills(shownId: Long? = nextUnpaidBill()?.id): List<Bill> {
        return mutableBills
            .filterNot { it.id == shownId }
            .sortedWith(compareBy<Bill>({ it.isPaid }, { it.dueDate }))
    }

    /** Returns up to [count] readings of any type, newest first. */
    fun latestReadings(count: Int): List<Reading> =
        mutableReadings.sortedWith(chronologicalOrder.reversed()).take(count)

    private fun replaceBill(id: Long, transform: (Bill) -> Bill) {
        val index = mutableBills.indexOfFirst { it.id == id }
        require(index >= 0) { "No bill with id $id" }
        val bill = transform(mutableBills[index]).also { mutableBills[index] = it }
        write { billDao().update(bill.toEntity()); splitDao().replaceForBill(bill.id, bill.splits()) }
    }

    // Each house has its own meters, so readings are never compared across houses.
    private fun readingsOf(type: UtilityType, houseId: Long, excludingId: Long? = null): List<Reading> =
        mutableReadings.filter { it.type == type && it.houseId == houseId && it.id != excludingId }

    private fun readingsIn(type: UtilityType, yearMonth: YearMonth): List<Reading> =
        mutableReadings.filter { it.type == type && YearMonth.from(it.date) == yearMonth }
}

private fun Reading.toEntity() = ReadingEntity(id, houseId, type, value, date, tariff, photoUri)

private fun ReadingEntity.toModel() = Reading(id, type, value, date, tariff, houseId, photoUri)

private fun Bill.toEntity() = BillEntity(id, houseId, type, amount, periodLabel, dueDate, isPaid)

private fun Bill.splits() = sharedWith.map { SplitEntity(id, it) }

private fun BillEntity.toModel(splits: List<SplitEntity>) = Bill(
    id, type, amount, periodLabel, dueDate, isPaid,
    sharedWith = splits.filter { it.billId == id }.mapTo(linkedSetOf()) { it.housemateId },
    houseId = houseId
)

private fun HouseEntity.toModel(tariffs: List<TariffEntity>) = House(
    id, name, latitude, longitude,
    tariffs = tariffs.filter { it.houseId == id }.associate { it.type to it.tariff }
)

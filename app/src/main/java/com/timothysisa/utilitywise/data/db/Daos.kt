package com.timothysisa.utilitywise.data.db

import androidx.room.*
import com.timothysisa.utilitywise.model.UtilityType
import kotlinx.coroutines.flow.Flow

/** The writes that every table has. */
interface WriteDao<T> {
    @Insert suspend fun insert(item: T)
    @Update suspend fun update(item: T)
    @Delete suspend fun delete(item: T)
}

/** Reads and writes houses. */
@Dao
interface HouseDao : WriteDao<HouseEntity> {
    @Query("SELECT * FROM houses WHERE id = :id") suspend fun getById(id: Long): HouseEntity?
    @Query("SELECT * FROM houses ORDER BY id") fun getAll(): Flow<List<HouseEntity>>
}

/** Reads and writes tariffs. A tariff is found by its house and utility type. */
@Dao
interface TariffDao : WriteDao<TariffEntity> {
    @Query("SELECT * FROM tariffs WHERE houseId = :houseId AND type = :type")
    suspend fun getById(houseId: Long, type: UtilityType): TariffEntity?
    @Query("SELECT * FROM tariffs ORDER BY houseId, type") fun getAll(): Flow<List<TariffEntity>>
}

/** Reads and writes housemates. */
@Dao
interface HousemateDao : WriteDao<HousemateEntity> {
    @Query("SELECT * FROM housemates WHERE id = :id") suspend fun getById(id: Long): HousemateEntity?
    @Query("SELECT * FROM housemates ORDER BY id") fun getAll(): Flow<List<HousemateEntity>>
}

/** Reads and writes meter readings. */
@Dao
interface ReadingDao : WriteDao<ReadingEntity> {
    @Query("SELECT * FROM readings WHERE id = :id") suspend fun getById(id: Long): ReadingEntity?
    @Query("SELECT * FROM readings ORDER BY id") fun getAll(): Flow<List<ReadingEntity>>
    @Query("SELECT COALESCE(MAX(id), 0) + 1 FROM readings") suspend fun nextId(): Long
}

/** Reads and writes bills. */
@Dao
interface BillDao : WriteDao<BillEntity> {
    @Query("SELECT * FROM bills WHERE id = :id") suspend fun getById(id: Long): BillEntity?
    @Query("SELECT * FROM bills ORDER BY id") fun getAll(): Flow<List<BillEntity>>
    @Query("SELECT COALESCE(MAX(id), 0) + 1 FROM bills") suspend fun nextId(): Long
}

/** Reads and writes who shares each bill. */
@Dao
interface SplitDao : WriteDao<SplitEntity> {
    @Query("SELECT * FROM splits WHERE billId = :billId AND housemateId = :housemateId")
    suspend fun getById(billId: Long, housemateId: Long): SplitEntity?
    @Query("SELECT * FROM splits ORDER BY billId, housemateId") fun getAll(): Flow<List<SplitEntity>>
    @Query("DELETE FROM splits WHERE billId = :billId") suspend fun deleteForBill(billId: Long)

    /** Changes who shares a bill. It all happens or nothing happens. */
    @Transaction
    suspend fun replaceForBill(billId: Long, splits: List<SplitEntity>) {
        deleteForBill(billId)
        splits.forEach { insert(it) }
    }
}

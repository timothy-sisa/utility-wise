package com.timothysisa.utilitywise.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.ForeignKey.Companion.CASCADE
import androidx.room.Index
import androidx.room.PrimaryKey
import com.timothysisa.utilitywise.model.UtilityType
import java.time.LocalDate

/** A saved house. Its tariffs are in [TariffEntity]. */
@Entity(tableName = "houses")
data class HouseEntity(@PrimaryKey val id: Long, val name: String, val latitude: Double, val longitude: Double)

/** The price of one utility in one house. */
@Entity(
    tableName = "tariffs",
    primaryKeys = ["houseId", "type"],
    foreignKeys = [ForeignKey(HouseEntity::class, ["id"], ["houseId"], onDelete = CASCADE)]
)
data class TariffEntity(val houseId: Long, val type: UtilityType, val tariff: Double)

/** A person who can share bills. */
@Entity(tableName = "housemates")
data class HousemateEntity(@PrimaryKey val id: Long, val name: String)

/** A meter reading taken in a house. */
@Entity(
    tableName = "readings",
    foreignKeys = [ForeignKey(HouseEntity::class, ["id"], ["houseId"], onDelete = CASCADE)],
    indices = [Index("houseId")]
)
data class ReadingEntity(
    @PrimaryKey val id: Long,
    val houseId: Long,
    val type: UtilityType,
    val value: Double,
    val date: LocalDate,
    val tariff: Double,
    val photoUri: String? = null
)

/** A bill for a house. The people who share it are in [SplitEntity]. */
@Entity(
    tableName = "bills",
    foreignKeys = [ForeignKey(HouseEntity::class, ["id"], ["houseId"], onDelete = CASCADE)],
    indices = [Index("houseId")]
)
data class BillEntity(
    @PrimaryKey val id: Long,
    val houseId: Long,
    val type: UtilityType,
    val amount: Double,
    val periodLabel: String,
    val dueDate: LocalDate,
    val isPaid: Boolean
)

/** Says that one housemate shares one bill. */
@Entity(
    tableName = "splits",
    primaryKeys = ["billId", "housemateId"],
    foreignKeys = [ForeignKey(BillEntity::class, ["id"], ["billId"], onDelete = CASCADE)]
)
data class SplitEntity(val billId: Long, val housemateId: Long)

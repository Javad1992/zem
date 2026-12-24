package com.zemme.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "commitments")
data class CommitmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String,
    val unit: String = "مورد",
    val targetCount: Int = 0,
    val breakdown: String = "",
    val note: String = "",
    val amountToman: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val archived: Boolean = false
)

@Entity(tableName = "activities")
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val commitmentId: Long,
    val amountToman: Long = 0,
    val quantity: Int = 0,
    val breakdown: String = "",
    val note: String = "",
    val occurredAt: Long = System.currentTimeMillis(),
    val isPayment: Boolean = false
)

@Entity(tableName = "plans")
data class PlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val dateKey: String,
    val timeLabel: String = "",
    val completed: Boolean = false
)

@Dao
interface ZemmeDao {
    @Query("SELECT * FROM commitments WHERE archived = 0 ORDER BY createdAt DESC") fun activeCommitments(): Flow<List<CommitmentEntity>>
    @Query("SELECT * FROM commitments ORDER BY createdAt DESC") fun allCommitments(): Flow<List<CommitmentEntity>>
    @Query("SELECT * FROM commitments ORDER BY createdAt DESC") suspend fun commitmentsSnapshot(): List<CommitmentEntity>
    @Query("SELECT * FROM commitments WHERE id = :id LIMIT 1") fun commitment(id: Long): Flow<CommitmentEntity?>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCommitment(item: CommitmentEntity): Long
    @Query("UPDATE commitments SET archived = 1 WHERE id = :id") suspend fun archiveCommitment(id: Long)
    @Query("SELECT * FROM activities ORDER BY occurredAt DESC") fun allActivities(): Flow<List<ActivityEntity>>
    @Query("SELECT * FROM activities ORDER BY occurredAt DESC") suspend fun activitiesSnapshot(): List<ActivityEntity>
    @Query("SELECT * FROM activities WHERE commitmentId = :id ORDER BY occurredAt DESC") fun activitiesFor(id: Long): Flow<List<ActivityEntity>>
    @Insert suspend fun insertActivity(item: ActivityEntity): Long
    @Query("SELECT * FROM plans ORDER BY dateKey, timeLabel") fun allPlans(): Flow<List<PlanEntity>>
    @Query("SELECT * FROM plans ORDER BY dateKey, timeLabel") suspend fun plansSnapshot(): List<PlanEntity>
    @Insert suspend fun insertPlan(item: PlanEntity): Long
    @Query("UPDATE plans SET completed = :done WHERE id = :id") suspend fun setPlanDone(id: Long, done: Boolean)

    @Query("DELETE FROM activities") suspend fun clearActivities()
    @Query("DELETE FROM commitments") suspend fun clearCommitments()
    @Query("DELETE FROM plans") suspend fun clearPlans()
    @androidx.room.Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCommitments(items: List<CommitmentEntity>)
    @androidx.room.Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertActivities(items: List<ActivityEntity>)
    @androidx.room.Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertPlans(items: List<PlanEntity>)

    @Transaction
    suspend fun restoreSnapshot(commitments: List<CommitmentEntity>, activities: List<ActivityEntity>, plans: List<PlanEntity>) {
        clearActivities()
        clearCommitments()
        clearPlans()
        if (commitments.isNotEmpty()) insertCommitments(commitments)
        if (activities.isNotEmpty()) insertActivities(activities)
        if (plans.isNotEmpty()) insertPlans(plans)
    }
}

@Database(entities = [CommitmentEntity::class, ActivityEntity::class, PlanEntity::class], version = 1, exportSchema = false)
abstract class ZemmeDatabase : RoomDatabase() { abstract fun dao(): ZemmeDao }

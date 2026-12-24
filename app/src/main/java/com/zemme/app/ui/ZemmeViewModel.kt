package com.zemme.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zemme.app.data.ActivityEntity
import com.zemme.app.data.CommitmentEntity
import com.zemme.app.data.PlanEntity
import com.zemme.app.data.ZemmeDao
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@HiltViewModel
class ZemmeViewModel @Inject constructor(private val dao: ZemmeDao) : ViewModel() {
    val active = dao.activeCommitments().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val all = dao.allCommitments().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val activities = dao.allActivities().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val plans = dao.allPlans().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addCommitment(title: String, type: String, target: Int, note: String, amount: Long, breakdown: String = "") {
        if (title.isBlank()) return
        viewModelScope.launch { dao.insertCommitment(CommitmentEntity(title = title.trim(), type = type, targetCount = target.coerceAtLeast(0), breakdown = breakdown, unit = if (amount > 0) "تومان" else "مورد", note = note.trim(), amountToman = amount.coerceAtLeast(0))) }
    }

    fun addActivity(commitmentId: Long, quantity: Int, amount: Long, note: String, payment: Boolean, breakdown: String = "") {
        viewModelScope.launch { dao.insertActivity(ActivityEntity(commitmentId = commitmentId, quantity = quantity.coerceAtLeast(0), breakdown = breakdown, amountToman = amount.coerceAtLeast(0), note = note.trim(), isPayment = payment)) }
    }

    fun archive(id: Long) { viewModelScope.launch { dao.archiveCommitment(id) } }
    fun addPlan(title: String, date: String, time: String) {
        if (title.isNotBlank()) viewModelScope.launch { dao.insertPlan(PlanEntity(title = title.trim(), dateKey = date, timeLabel = time)) }
    }
    fun togglePlan(id: Long, done: Boolean) { viewModelScope.launch { dao.setPlanDone(id, done) } }

    suspend fun createBackupJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
            .put("format", "zemme-backup")
            .put("version", 1)
            .put("createdAt", System.currentTimeMillis())
        val commitments = JSONArray()
        dao.commitmentsSnapshot().forEach { item ->
            commitments.put(JSONObject()
                .put("id", item.id).put("title", item.title).put("type", item.type)
                .put("unit", item.unit).put("targetCount", item.targetCount)
                .put("breakdown", item.breakdown).put("note", item.note)
                .put("amountToman", item.amountToman).put("createdAt", item.createdAt)
                .put("archived", item.archived))
        }
        val activities = JSONArray()
        dao.activitiesSnapshot().forEach { item ->
            activities.put(JSONObject()
                .put("id", item.id).put("commitmentId", item.commitmentId)
                .put("amountToman", item.amountToman).put("quantity", item.quantity)
                .put("breakdown", item.breakdown).put("note", item.note)
                .put("occurredAt", item.occurredAt).put("isPayment", item.isPayment))
        }
        val plans = JSONArray()
        dao.plansSnapshot().forEach { item ->
            plans.put(JSONObject()
                .put("id", item.id).put("title", item.title).put("dateKey", item.dateKey)
                .put("timeLabel", item.timeLabel).put("completed", item.completed))
        }
        root.put("commitments", commitments).put("activities", activities).put("plans", plans).toString(2)
    }

    suspend fun restoreBackupJson(json: String) = withContext(Dispatchers.IO) {
        val root = JSONObject(json)
        require(root.getString("format") == "zemme-backup") { "فایل انتخاب‌شده پشتیبان ذمّه نیست." }
        require(root.getInt("version") == 1) { "نسخه فایل پشتیبان پشتیبانی نمی‌شود." }
        val commitmentsJson = root.getJSONArray("commitments")
        val activitiesJson = root.getJSONArray("activities")
        val plansJson = root.getJSONArray("plans")
        val commitments = buildList {
            for (i in 0 until commitmentsJson.length()) {
                val x = commitmentsJson.getJSONObject(i)
                add(CommitmentEntity(
                    id = x.getLong("id"), title = x.getString("title"), type = x.getString("type"),
                    unit = x.optString("unit", "مورد"), targetCount = x.optInt("targetCount"),
                    breakdown = x.optString("breakdown"), note = x.optString("note"),
                    amountToman = x.optLong("amountToman"), createdAt = x.optLong("createdAt"),
                    archived = x.optBoolean("archived")
                ))
            }
        }
        val activities = buildList {
            for (i in 0 until activitiesJson.length()) {
                val x = activitiesJson.getJSONObject(i)
                add(ActivityEntity(
                    id = x.getLong("id"), commitmentId = x.getLong("commitmentId"),
                    amountToman = x.optLong("amountToman"), quantity = x.optInt("quantity"),
                    breakdown = x.optString("breakdown"), note = x.optString("note"),
                    occurredAt = x.optLong("occurredAt"), isPayment = x.optBoolean("isPayment")
                ))
            }
        }
        val plans = buildList {
            for (i in 0 until plansJson.length()) {
                val x = plansJson.getJSONObject(i)
                add(PlanEntity(
                    id = x.getLong("id"), title = x.getString("title"),
                    dateKey = x.getString("dateKey"), timeLabel = x.optString("timeLabel"),
                    completed = x.optBoolean("completed")
                ))
            }
        }
        require(activities.all { a -> commitments.any { it.id == a.commitmentId } }) {
            "ساختار فایل پشتیبان معتبر نیست."
        }
        dao.restoreSnapshot(commitments, activities, plans)
    }

    companion object {
        val financialTypes = setOf("خمس", "زکات", "کفاره")
        val types = listOf("نماز قضا", "روزه قضا", "خمس", "زکات", "نذر", "کفاره", "حق الناس")
    }
}

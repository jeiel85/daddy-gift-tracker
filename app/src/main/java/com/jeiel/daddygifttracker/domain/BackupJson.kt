package com.jeiel.daddygifttracker.domain

import com.jeiel.daddygifttracker.data.Direction
import com.jeiel.daddygifttracker.data.HostEvent
import com.jeiel.daddygifttracker.data.Ledger
import com.jeiel.daddygifttracker.data.LedgerRecord
import com.jeiel.daddygifttracker.data.Person
import com.jeiel.daddygifttracker.data.Schedule
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class BackupFormatException(message: String) : Exception(message)

/** 장부 전체를 담는 백업 파일. 읽을 때 앞뒤가 맞는지 확인해, 깨진 파일로 장부를 덮어쓰지 않게 한다. */
object BackupJson {
    private const val APP = "gyeongjosa"
    private const val VERSION = 1

    fun write(ledger: Ledger, exportedAt: Long): String = JSONObject()
        .put("app", APP)
        .put("version", VERSION)
        .put("exportedAt", exportedAt)
        .put("people", ledger.people.toJson {
            put("id", it.id).put("name", it.name).put("relation", it.relationType).put("group", it.groupName)
                .put("phone", it.phone).put("memo", it.memo).put("importance", it.importance)
                .put("birthday", it.birthday).put("createdAt", it.createdAt)
        })
        .put("records", ledger.records.toJson {
            put("id", it.id).put("personId", it.personId).put("direction", it.direction.name).put("kind", it.kind)
                .put("amount", it.amount).put("gift", it.gift).put("date", it.date).put("place", it.place)
                .put("memo", it.memo).put("hostEventId", it.hostEventId ?: JSONObject.NULL).put("thanked", it.thanked)
        })
        .put("hostEvents", ledger.hostEvents.toJson {
            put("id", it.id).put("title", it.title).put("kind", it.kind).put("date", it.date).put("place", it.place)
        })
        .put("schedules", ledger.schedules.toJson {
            put("id", it.id).put("personId", it.personId ?: JSONObject.NULL).put("title", it.title).put("kind", it.kind)
                .put("date", it.date).put("time", it.time).put("place", it.place).put("memo", it.memo).put("isDone", it.isDone)
        })
        .toString()

    fun read(text: String): Ledger = try {
        val root = JSONObject(text.removePrefix("\uFEFF"))
        if (root.optString("app") != APP) throw BackupFormatException("이 앱에서 만든 백업 파일이 아니에요")
        if (root.getInt("version") > VERSION) throw BackupFormatException("더 새로운 버전에서 만든 백업이에요. 앱을 업데이트해 주세요")
        val ledger = Ledger(
            people = root.getJSONArray("people").map {
                Person(
                    it.getInt("id"), it.getString("name"), it.getString("relation"), it.getString("group"),
                    it.getString("phone"), it.getString("memo"), it.getInt("importance"),
                    it.getString("birthday"), it.getLong("createdAt"),
                )
            },
            records = root.getJSONArray("records").map {
                LedgerRecord(
                    it.getInt("id"), it.getInt("personId"), Direction.valueOf(it.getString("direction")),
                    it.getString("kind"), it.getLong("amount"), it.getString("gift"), it.getString("date"),
                    it.getString("place"), it.getString("memo"), it.intOrNull("hostEventId"), it.getBoolean("thanked"),
                )
            },
            hostEvents = root.getJSONArray("hostEvents").map {
                HostEvent(it.getInt("id"), it.getString("title"), it.getString("kind"), it.getString("date"), it.getString("place"))
            },
            schedules = root.getJSONArray("schedules").map {
                Schedule(
                    it.getInt("id"), it.intOrNull("personId"), it.getString("title"), it.getString("kind"),
                    it.getString("date"), it.getString("time"), it.getString("place"), it.getString("memo"), it.getBoolean("isDone"),
                )
            },
        )
        check(ledger)
        ledger
    } catch (e: JSONException) {
        throw BackupFormatException("백업 파일이 깨졌거나 다른 파일이에요")
    } catch (e: IllegalArgumentException) {
        throw BackupFormatException("백업 파일의 내용이 올바르지 않아요")
    }

    private fun check(ledger: Ledger) {
        val people = ledger.people.map { it.id }.toSet()
        val events = ledger.hostEvents.map { it.id }.toSet()
        require(people.size == ledger.people.size && events.size == ledger.hostEvents.size)
        require(ledger.records.map { it.id }.toSet().size == ledger.records.size)
        require(ledger.schedules.map { it.id }.toSet().size == ledger.schedules.size)
        require((people + events + ledger.records.map { it.id } + ledger.schedules.map { it.id }).all { it > 0 })
        require(ledger.records.all {
            it.personId in people && (it.hostEventId == null || it.hostEventId in events) &&
                it.amount in 0..AmountInput.MAX_AMOUNT && (it.date.isEmpty() || DateInput.isValid(it.date))
        })
        require(ledger.schedules.all { (it.personId == null || it.personId in people) && DateInput.isValid(it.date) })
    }

    private fun <T> List<T>.toJson(fill: JSONObject.(T) -> JSONObject): JSONArray =
        JSONArray().also { array -> forEach { array.put(JSONObject().fill(it)) } }

    private fun <T> JSONArray.map(read: (JSONObject) -> T): List<T> = List(length()) { read(getJSONObject(it)) }

    private fun JSONObject.intOrNull(key: String): Int? = if (isNull(key)) null else getInt(key)
}

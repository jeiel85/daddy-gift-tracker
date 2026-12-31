package com.jeiel.daddygifttracker.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [Person::class, LedgerRecord::class, HostEvent::class, Schedule::class],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): LedgerDao

    companion object {
        const val NAME = "gyeongjosa_database"

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: open(context.applicationContext, NAME).also { instance = it }
        }

        // 업그레이드 경로가 빠지면 장부를 비우는 대신 여는 데 실패해야 한다. 그래서 fallbackToDestructiveMigration을 쓰지 않는다.
        fun open(context: Context, name: String): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, name)
                .addMigrations(FROM_1_TO_2)
                .build()

        /**
         * 1.1 장부를 옮긴다. 보낸 돈과 받은 돈이 한 줄에 같이 있던 기록은 두 건으로 나누고,
         * 사람이 지워져 주인을 잃은 기록은 '이름 없음'을 만들어 붙인다.
         */
        val FROM_1_TO_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `host_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, `kind` TEXT NOT NULL, `date` TEXT NOT NULL, `place` TEXT NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ledger_records` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`personId` INTEGER NOT NULL, `direction` TEXT NOT NULL, `kind` TEXT NOT NULL, " +
                        "`amount` INTEGER NOT NULL, `gift` TEXT NOT NULL, `date` TEXT NOT NULL, `place` TEXT NOT NULL, " +
                        "`memo` TEXT NOT NULL, `hostEventId` INTEGER, `thanked` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`personId`) REFERENCES `persons`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                        "FOREIGN KEY(`hostEventId`) REFERENCES `host_events`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ledger_records_personId` ON `ledger_records` (`personId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_ledger_records_hostEventId` ON `ledger_records` (`hostEventId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `schedules` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`personId` INTEGER, `title` TEXT NOT NULL, `kind` TEXT NOT NULL, `date` TEXT NOT NULL, " +
                        "`time` TEXT NOT NULL, `place` TEXT NOT NULL, `memo` TEXT NOT NULL, `isDone` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`personId`) REFERENCES `persons`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_schedules_personId` ON `schedules` (`personId`)")

                db.execSQL(
                    "INSERT INTO persons (id, name, relationType, groupName, phone, memo, importance, birthday, createdAt) " +
                        "SELECT DISTINCT personId, '이름 없음', '', '', '', '', 3, '', 0 FROM " +
                        "(SELECT personId FROM event_records UNION SELECT personId FROM relationship_reminders) " +
                        "WHERE personId NOT IN (SELECT id FROM persons)"
                )
                val columns = "(personId, direction, kind, amount, gift, date, place, memo, hostEventId, thanked)"
                db.execSQL(
                    "INSERT INTO ledger_records $columns SELECT personId, 'GIVEN', eventType, amountGiven, '', date, " +
                        "location, memo, NULL, 0 FROM event_records WHERE amountGiven > 0 OR amountReceived <= 0 ORDER BY id"
                )
                db.execSQL(
                    "INSERT INTO ledger_records $columns SELECT personId, 'RECEIVED', eventType, amountReceived, '', date, " +
                        "location, memo, NULL, 0 FROM event_records WHERE amountReceived > 0 ORDER BY id"
                )
                db.execSQL(
                    "INSERT INTO schedules (id, personId, title, kind, date, time, place, memo, isDone) " +
                        "SELECT id, personId, title, '기타', reminderDate, '', '', '', isDone FROM relationship_reminders"
                )
                db.execSQL("DROP TABLE event_records")
                db.execSQL("DROP TABLE relationship_reminders")
            }
        }
    }
}

package app.wayfarer.shared.data

import android.content.Context
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import app.cash.sqldelight.db.SqlDriver
import app.wayfarer.shared.db.WayfarerDatabase

actual class DatabaseDriverFactory(private val context: Context) {
    actual fun create(): SqlDriver = AndroidSqliteDriver(WayfarerDatabase.Schema, context, "wayfarer.db")
}

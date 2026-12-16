package app.wayfarer.shared.data

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import app.wayfarer.shared.db.WayfarerDatabase

actual class DatabaseDriverFactory {
    actual fun create(): SqlDriver = NativeSqliteDriver(WayfarerDatabase.Schema, "wayfarer.db")
}

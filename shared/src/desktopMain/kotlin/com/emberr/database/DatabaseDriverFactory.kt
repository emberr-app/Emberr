// Opens the AI index database on desktop.
package com.emberr.database

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.emberr.database.EmberrDatabase
import java.io.File

/** Opens the AI index in the given file. */
class DatabaseDriverFactory(private val aiIndexFile: File) {

    /** Opens the file, creating it with its tables when it is missing. */
    fun createDriver(): SqlDriver {
        aiIndexFile.parentFile?.mkdirs()

        val isNewDatabase = !aiIndexFile.exists()
        val driver = JdbcSqliteDriver("jdbc:sqlite:${aiIndexFile.absolutePath}")

        if (isNewDatabase) {
            EmberrDatabase.Schema.create(driver)
        }

        return driver
    }
}
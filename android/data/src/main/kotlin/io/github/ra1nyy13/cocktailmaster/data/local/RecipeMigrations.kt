package io.github.ra1nyy13.cocktailmaster.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal val MIGRATION_1_2 =
    object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE INDEX index_recipes_saved_at_id ON recipes(saved_at DESC, id ASC)")
        }
    }

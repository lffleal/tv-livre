/*
 * This file is part of TV Livre, based on OpenTV.
 * Licensed under the GNU General Public License v3.0 or later.
 */
package app.opentv.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * TV Livre 1.0.37 drops the tables of the features that were taken out. The one thing that must
 * survive the upgrade is the account and the favourites — this builds a v13 database as the
 * previous version left it and checks they are still there after the migration.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = android.app.Application::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        OpenTvDatabase::class.java,
    )

    @Test
    fun `13 to 14 keeps the account and the favourites`() {
        // The old schemas are only packed into the debug build's assets (see app/build.gradle.kts).
        assumeTrue(app.opentv.BuildConfig.DEBUG)
        helper.createDatabase(DB, 13).use { db ->
            db.execSQL(
                "INSERT INTO sources (id, name, kind, url, userAgent, liveFormat, enabled, lastCatalogSyncMillis) " +
                    "VALUES (1, 'Conta', 'XTREAM', 'http://example.invalid', 'UA', 'TS', 1, 0)",
            )
            db.execSQL(
                "INSERT INTO channels (id, sourceId, streamId, name, displayName, groupKey, qualityRank, " +
                    "qualityLabel, streamUrl, favourite, hidden, sortIndex, lastSeenMillis) " +
                    "VALUES (7, 1, '100', 'Sport TV 1 HD', 'Sport TV 1', 'sporttv1', 2, 'HD', 'http://x/100', 1, 0, 3, 0)",
            )
            db.execSQL("INSERT INTO categories (id, sourceId, name, kind, sortIndex) VALUES ('1', 1, 'Desporto', 'LIVE', 0)")
            db.execSQL("INSERT INTO categories (id, sourceId, name, kind, sortIndex) VALUES ('9', 1, 'Filmes', 'MOVIE', 0)")
        }

        helper.runMigrationsAndValidate(DB, 14, true, OpenTvDatabase.MIGRATION_13_14).use { db ->
            db.query("SELECT name, favourite, sortIndex FROM channels WHERE id = 7").use { c ->
                assertThat(c.moveToFirst()).isTrue()
                assertThat(c.getString(0)).isEqualTo("Sport TV 1 HD")
                assertThat(c.getInt(1)).isEqualTo(1)
                assertThat(c.getInt(2)).isEqualTo(3)
            }
            db.query("SELECT COUNT(*) FROM sources").use { c ->
                c.moveToFirst(); assertThat(c.getInt(0)).isEqualTo(1)
            }
            db.query("SELECT kind FROM categories").use { c ->
                assertThat(c.count).isEqualTo(1)
                c.moveToFirst(); assertThat(c.getString(0)).isEqualTo("LIVE")
            }
            db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name IN ('movies', 'recordings', 'profiles')").use { c ->
                assertThat(c.count).isEqualTo(0)
            }
        }
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}

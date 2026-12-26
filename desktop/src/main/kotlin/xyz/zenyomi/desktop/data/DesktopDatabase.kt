package xyz.zenyomi.desktop.data

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import tachiyomi.data.Database
import tachiyomi.data.DateColumnAdapter
import tachiyomi.data.FetchTypeColumnAdapter
import tachiyomi.data.MangaUpdateStrategyColumnAdapter
import tachiyomi.data.AnimeUpdateStrategyColumnAdapter
import tachiyomi.data.MemoColumnAdapter
import tachiyomi.data.StringListColumnAdapter
import data.Chapters
import data.History
import data.Mangas
import dataanime.Animehistory
import dataanime.Animes
import dataanime.Episodes
import tachiyomi.mi.data.AnimeDatabase
import java.nio.file.Files
import java.nio.file.Path

class DesktopDatabase(
    mangaDbPath: Path = DesktopPaths.databaseFile,
    animeDbPath: Path = DesktopPaths.animeDatabaseFile,
) {
    val mangaDriver: JdbcSqliteDriver = createDriver(mangaDbPath, Database.Schema)
    val animeDriver: JdbcSqliteDriver = createDriver(animeDbPath, AnimeDatabase.Schema)

    val mangaDatabase: Database = Database(
        driver = mangaDriver,
        historyAdapter = History.Adapter(
            last_readAdapter = DateColumnAdapter,
        ),
        mangasAdapter = Mangas.Adapter(
            genreAdapter = StringListColumnAdapter,
            update_strategyAdapter = MangaUpdateStrategyColumnAdapter,
            memoAdapter = MemoColumnAdapter,
        ),
        chaptersAdapter = Chapters.Adapter(
            memoAdapter = MemoColumnAdapter,
        ),
    )

    val animeDatabase: AnimeDatabase = AnimeDatabase(
        driver = animeDriver,
        animehistoryAdapter = Animehistory.Adapter(
            last_seenAdapter = DateColumnAdapter,
        ),
        animesAdapter = Animes.Adapter(
            genreAdapter = StringListColumnAdapter,
            update_strategyAdapter = AnimeUpdateStrategyColumnAdapter,
            fetch_typeAdapter = FetchTypeColumnAdapter,
            memoAdapter = MemoColumnAdapter,
        ),
        episodesAdapter = Episodes.Adapter(
            memoAdapter = MemoColumnAdapter,
        ),
    )

    private fun createDriver(
        dbPath: Path,
        schema: SqlSchema<QueryResult.Value<Unit>>,
    ): JdbcSqliteDriver {
        val isNew = !Files.exists(dbPath)
        val driver = JdbcSqliteDriver("jdbc:sqlite:${dbPath.toAbsolutePath()}")
        if (isNew) {
            schema.create(driver)
        }
        return driver
    }

    fun close() {
        mangaDriver.close()
        animeDriver.close()
    }
}

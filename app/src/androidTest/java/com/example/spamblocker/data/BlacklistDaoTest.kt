package com.example.spamblocker.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BlacklistDaoTest {
    private lateinit var db: AppDatabase
    private lateinit var dao: BlacklistDao

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(
            context, AppDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = db.blacklistDao()
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun databaseCreationIsNotNull() {
        assertNotNull(db)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val realDb = AppDatabase.getDatabase(context)
        assertNotNull(realDb)
    }

    @Test
    fun insertAndFindExactMatch() {
        val rule = BlacklistRule(
            number = "+393331234567",
            matchType = MatchType.EXACT,
            action = BlockAction.BLOCK
        )
        dao.insertRule(rule)

        // Exact match should be found
        val found = dao.findMatchingRule("+393331234567")
        assertNotNull(found)
        assertEquals(BlockAction.BLOCK, found?.action)

        // Prefix match shouldn't trigger exact match rule
        val notFound = dao.findMatchingRule("+39333123456789")
        assertNull(notFound)
    }

    @Test
    fun insertAndFindPrefixMatch() {
        val rule = BlacklistRule(
            number = "+393331234", // Root number
            matchType = MatchType.PREFIX,
            action = BlockAction.SILENCE
        )
        dao.insertRule(rule)

        // Exact match of root should be found
        val foundExact = dao.findMatchingRule("+393331234")
        assertNotNull(foundExact)
        assertEquals(BlockAction.SILENCE, foundExact?.action)

        // Number starting with the root should be found (wildcard)
        val foundPrefix = dao.findMatchingRule("+3933312340000")
        assertNotNull(foundPrefix)
        assertEquals(BlockAction.SILENCE, foundPrefix?.action)

        // Different number should not be found
        val notFound = dao.findMatchingRule("+393335555555")
        assertNull(notFound)
    }

    @Test
    fun testDeleteRule() {
        val rule = BlacklistRule(number = "123", matchType = MatchType.EXACT, action = BlockAction.BLOCK)
        dao.insertRule(rule)
        
        var found = dao.findMatchingRule("123")
        assertNotNull(found)

        dao.deleteRule(found!!)
        found = dao.findMatchingRule("123")
        assertNull(found)
    }
}

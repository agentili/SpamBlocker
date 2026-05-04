package com.example.spamblocker

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.spamblocker.data.*
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Test di integrazione per validare la funzionalità CORE dell'applicazione:
 * Il filtraggio delle chiamate tramite la blacklist, garantendo che il blocco
 * e il silenzio funzionino correttamente anche con formati di numero diversi.
 */
@RunWith(AndroidJUnit4::class)
class CallBlockingIntegrationTest {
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
    fun testExactBlockWithDifferentFormats() {
        // Inseriamo un numero in formato "pulito"
        dao.insertRule(BlacklistRule(number = "3331234567", matchType = MatchType.EXACT, action = BlockAction.BLOCK))
        
        val rules = dao.getAllRulesSync()
        
        // Caso 1: Chiamata con prefisso internazionale +39
        val match1 = CallFilterEngine.findMatchingRule("+393331234567", rules)
        assertNotNull("Dovrebbe bloccare con prefisso +39", match1)
        assertEquals(BlockAction.BLOCK, match1?.action)
        
        // Caso 2: Chiamata con prefisso internazionale 0039
        val match2 = CallFilterEngine.findMatchingRule("00393331234567", rules)
        assertNotNull("Dovrebbe bloccare con prefisso 0039", match2)
        
        // Caso 3: Chiamata uguale
        val match3 = CallFilterEngine.findMatchingRule("3331234567", rules)
        assertNotNull("Dovrebbe bloccare numero esatto", match3)
        
        // Caso 4: Numero diverso
        val noMatch = CallFilterEngine.findMatchingRule("3337654321", rules)
        assertNull("Non dovrebbe bloccare numero diverso", noMatch)
    }

    @Test
    fun testPrefixSilence() {
        // Inseriamo un prefisso (es. numeri che iniziano per 0280)
        dao.insertRule(BlacklistRule(number = "0280", matchType = MatchType.PREFIX, action = BlockAction.SILENCE))
        
        val rules = dao.getAllRulesSync()
        
        // Caso 1: Numero che inizia col prefisso
        val match1 = CallFilterEngine.findMatchingRule("028012345", rules)
        assertNotNull("Dovrebbe silenziare numero con prefisso matchante", match1)
        assertEquals(BlockAction.SILENCE, match1?.action)
        
        // Caso 2: Altro numero con stesso prefisso
        val match2 = CallFilterEngine.findMatchingRule("028099999", rules)
        assertNotNull(match2)
        
        // Caso 3: Numero che NON inizia col prefisso
        val noMatch = CallFilterEngine.findMatchingRule("027012345", rules)
        assertNull(noMatch)
    }

    @Test
    fun testSafetyAgainstEmptyRules() {
        // Inseriamo una regola che normalizzata diventerebbe vuota (es. solo simboli)
        // Questo potrebbe accadere per errore o bug nell'importazione
        dao.insertRule(BlacklistRule(number = "+++", matchType = MatchType.PREFIX, action = BlockAction.BLOCK))
        
        val rules = dao.getAllRulesSync()
        
        // Non deve bloccare una chiamata legittima!
        val noMatch = CallFilterEngine.findMatchingRule("3331234567", rules)
        assertNull("Una regola vuota non deve mai bloccare tutto!", noMatch)
    }
    
    @Test
    fun testUniquenessConstraint() {
        dao.insertRule(BlacklistRule(number = "123", matchType = MatchType.EXACT))
        
        // Il secondo inserimento dello stesso numero dovrebbe sovrascrivere o essere ignorato 
        // (dipende da OnConflictStrategy.REPLACE)
        dao.insertRule(BlacklistRule(number = "123", matchType = MatchType.PREFIX, action = BlockAction.SILENCE))
        
        val rules = dao.getAllRulesSync()
        assertEquals("Dovrebbe esserci solo una regola per lo stesso numero", 1, rules.size)
        assertEquals(MatchType.PREFIX, rules[0].matchType)
        assertEquals(BlockAction.SILENCE, rules[0].action)
    }
}

# SpamBlocker - Piano di Sviluppo e Stato Avanzamento

Questo documento contiene il piano d'azione per lo sviluppo dell'app SpamBlocker e lo stato attuale di ogni task.

## Stato Globale: 100% completato ✅

---

### ✅ Task 1: Configurazione di base e Architettura UI
*   **Stato:** COMPLETATO
*   **Descrizione:** Configurazione Jetpack Compose, Material 3, e struttura della MainActivity.
*   **Risultato:** App con TopAppBar, menù ad hamburger in alto a destra e navigazione base.

### ✅ Task 2: Database Locale (Room) per la Blacklist
*   **Stato:** COMPLETATO
*   **Descrizione:** Creazione tabelle per archiviare le regole di blocco (numeri esatti e prefissi).
*   **Risultato:** `AppDatabase`, `BlacklistRule` e `BlacklistDao` pronti all'uso con query di ricerca wildcard.

### ✅ Task 3: Core Logic - Intercettazione Chiamate (CallScreeningService)
*   **Stato:** COMPLETATO
*   **Descrizione:** Implementazione del servizio di sistema per filtrare le chiamate in tempo reale.
*   **Risultato:** `CallBlockerService` funzionante che interroga il DB e decide se bloccare o silenziare la chiamata. Gestione del ruolo "Call Screener".

### ✅ Task 4: UI Principale e Integrazione Registro Chiamate
*   **Stato:** COMPLETATO
*   **Descrizione:** Lettura del registro chiamate di sistema e UI per aggiungere numeri alla blacklist.
*   **Risultato:** Elenco chiamate visibile nella home e gestione completa della blacklist con schede grafiche.

### ✅ Task 5: Funzionalità di Importazione ed Esportazione
*   **Stato:** COMPLETATO
*   **Descrizione:** Esportazione e importazione della blacklist da file TXT o CSV tramite Storage Access Framework.
*   **Risultato:** Parser CSV integrato con il sistema di file di Android. Esportazione e Importazione accessibili dal menù ad hamburger.

### ✅ Task 6: Schermate "Impostazioni" e "Info"
*   **Stato:** COMPLETATO
*   **Descrizione:** Completamento delle viste secondarie per configurazioni globali e informazioni sull'app.

---
**Note Tecniche:**
- Il progetto utilizza **Kotlin 2.0.0** e **AGP 9.2**.
- Supporto per **Android 10+** (API 29) grazie a `CallScreeningService`.
- Database **Room** con supporto per match di tipo radice.
- Normalizzazione dei numeri integrata per gestire prefissi internazionali (+39, 0039).

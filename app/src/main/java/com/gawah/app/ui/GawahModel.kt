package com.gawah.app.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gawah.app.core.Box
import com.gawah.app.core.Checks
import com.gawah.app.core.CorrectionMemory
import com.gawah.app.core.Entry
import com.gawah.app.core.Field
import com.gawah.app.core.HomeRecord
import com.gawah.app.core.Outcome
import com.gawah.app.core.Paper
import com.gawah.app.core.ParsedPaper
import com.gawah.app.core.Reading
import com.gawah.app.core.Sample
import com.gawah.app.core.SavedPrice
import com.gawah.app.core.WheelValues
import com.gawah.app.data.Files
import com.gawah.app.data.GawahDb
import com.gawah.app.data.LearnDb
import com.gawah.app.data.counts
import com.gawah.app.data.saw
import com.gawah.app.data.RecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The seven values on the Confirm screen, in sentence order. */
enum class Slot { Carat, Gross, Stones, Net, Loan, Photo, Price }

/** One value being confirmed: what is there now, what was read, and where on the photo it came from. */
data class SlotState(val entry: Entry<Long>, val original: Entry<Long>, val box: Box?)

/** Record screen draft. Weight and stones are in tenths of a gram (the wheel step). */
data class RecordDraft(
    val caratIndex: Int = 3, // 22
    val weightTenths: Int = 212,
    val stonesTenths: Int = 12,
    val photoPath: String? = null,
    val hallmarkPath: String? = null,
    val hallmarkCarat: Int? = null,
)

class GawahModel(app: Application) : AndroidViewModel(app) {
    private val dao = GawahDb.get(app).records()
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val learnDao = LearnDb.get(app).learned()

    /** How many things learned from corrections are in use (seen on at least two papers). */
    val learnedCount: StateFlow<Int> = learnDao.observeUsable(CorrectionMemory.MIN_SEEN)
        .catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    /** "Forget what I taught": everything learned from corrections is deleted. */
    fun forgetLearned() {
        viewModelScope.launch { runCatching { learnDao.clear() } }
        suggestions = emptyMap()
    }

    /** The last gold price typed for a real paper, and its day. Kept on the phone only. */
    private var savedPrice: SavedPrice? = runCatching {
        val r = prefs.getLong("price", 0L)
        if (r > 0 && prefs.contains("price_day")) SavedPrice(r, prefs.getLong("price_day", 0L)) else null
    }.getOrNull()

    private fun today(): Long = java.time.LocalDate.now().toEpochDay()

    /** An older price the person may choose to use again (never filled in by itself). */
    fun olderPrice(): SavedPrice? = savedPrice?.offerOn(today())

    /** Debug screenshots only: pretend a price was typed yesterday (not written to storage). */
    fun debugPriceFromYesterday(rupees: Long) {
        if (com.gawah.app.BuildConfig.DEBUG) savedPrice = SavedPrice(rupees, today() - 1)
    }

    private fun rememberPrice(typed: Long) {
        val next = SavedPrice.after(savedPrice, typed, today())
        if (next == null || next == savedPrice) return
        savedPrice = next
        prefs.edit().putLong("price", next.rupees).putLong("price_day", next.day).apply()
    }

    // If the database cannot be opened (for example, the phone is full), behave as if no record was saved.
    val record: StateFlow<RecordEntity?> = dao.observe()
        .catch { android.util.Log.w("Gawah", "record store failed", it); emit(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    enum class SaveState { Idle, Saving, Saved, Failed }

    /** Whether the last Save worked. "Saved" is only shown after the record is really written. */
    var saveState by mutableStateOf(SaveState.Idle)
        private set

    // ---------------- Record ----------------

    var draft by mutableStateOf(RecordDraft())
        private set

    /** Load the saved record (if any) into the draft when opening the Record screen. */
    fun openRecord() {
        saveState = SaveState.Idle
        val r = record.value
        draft = if (r == null) RecordDraft() else RecordDraft(
            caratIndex = WheelValues.CARATS.indexOf(r.carat).coerceAtLeast(0),
            weightTenths = r.grossMg / 100,
            stonesTenths = r.stonesMg / 100,
            photoPath = r.photoPath,
            hallmarkPath = r.hallmarkPath,
            hallmarkCarat = r.hallmarkCarat,
        )
    }

    fun updateDraft(d: RecordDraft) {
        draft = d.copy(stonesTenths = d.stonesTenths.coerceIn(0, WheelValues.maxStones(d.weightTenths)))
    }

    fun saveRecord() {
        val d = draft
        val app = getApplication<Application>()
        val old = record.value
        if (saveState == SaveState.Saving) return
        saveState = SaveState.Saving
        viewModelScope.launch {
            try {
            val photo = Files.keep(app, d.photoPath)
            val hallmark = Files.keep(app, d.hallmarkPath)
            // The photos have moved: point the draft at them, so a retry after a failure still has them.
            draft = draft.copy(photoPath = photo, hallmarkPath = hallmark)
            dao.put(
                RecordEntity(
                    carat = WheelValues.CARATS[d.caratIndex],
                    grossMg = d.weightTenths * 100,
                    stonesMg = d.stonesTenths.coerceAtMost(WheelValues.maxStones(d.weightTenths)) * 100,
                    hallmarkCarat = d.hallmarkCarat,
                    photoPath = photo,
                    hallmarkPath = hallmark,
                    savedAt = System.currentTimeMillis(),
                ),
            )
            // Replaced photos are removed so old pictures do not pile up.
            if (old != null) {
                if (old.photoPath != photo) Files.delete(old.photoPath)
                if (old.hallmarkPath != hallmark) Files.delete(old.hallmarkPath)
            }
            saveState = SaveState.Saved
            android.util.Log.i("Gawah", "record saved")
            } catch (e: Exception) {
                // Usually a full phone. Nothing is lost: the draft is still on screen.
                android.util.Log.w("Gawah", "save failed", e)
                saveState = SaveState.Failed
            }
        }
    }

    /** The record just deleted, kept for 5 seconds so Undo can bring it back. */
    var recentlyDeleted by mutableStateOf<RecordEntity?>(null)
        private set
    private var deleteJob: Job? = null

    fun deleteRecord() {
        val r = record.value ?: return
        recentlyDeleted = r
        deleteJob?.cancel()
        viewModelScope.launch { runCatching { dao.clear() } }
        draft = RecordDraft()
        deleteJob = viewModelScope.launch {
            delay(5_000)
            Files.delete(r.photoPath)
            Files.delete(r.hallmarkPath)
            recentlyDeleted = null
        }
    }

    fun undoDelete() {
        val r = recentlyDeleted ?: return
        deleteJob?.cancel()
        recentlyDeleted = null
        viewModelScope.launch { runCatching { dao.put(r) } }
        draft = RecordDraft(
            caratIndex = WheelValues.CARATS.indexOf(r.carat).coerceAtLeast(0),
            weightTenths = r.grossMg / 100, stonesTenths = r.stonesMg / 100,
            photoPath = r.photoPath, hallmarkPath = r.hallmarkPath, hallmarkCarat = r.hallmarkCarat,
        )
    }

    // ---------------- Scan ----------------

    var isSample by mutableStateOf(false)
        private set
    var scanBitmap by mutableStateOf<Bitmap?>(null)
        private set
    var parsed by mutableStateOf<ParsedPaper?>(null)
        private set

    /** The lines behind a real paper read in English letters, for learning from corrections. */
    private var reading: Reading? = null
    private var learnedFrom: Reading? = null

    /** Values offered as "Learned from your corrections". Never filled in by themselves. */
    var suggestions by mutableStateOf<Map<Slot, Long>>(emptyMap())
        private set

    /** Debug screenshots only: show a learned suggestion. */
    fun debugSuggest(slot: Slot, value: Long) {
        if (com.gawah.app.BuildConfig.DEBUG) suggestions = mapOf(slot to value)
    }

    fun startCheck(sample: Boolean) {
        isSample = sample
        scanBitmap = null
        parsed = null
        reading = null
        suggestions = emptyMap()
        resetSlots(null)
    }

    fun setScan(bitmap: Bitmap?, result: ParsedPaper?) {
        scanBitmap = bitmap
        parsed = result
        resetSlots(result)
        // Learned rules can suggest values, for the person to choose. The sample never learns.
        val r = if (isSample) null else Readings.of(result)
        reading = r
        suggestions = emptyMap()
        if (r != null) viewModelScope.launch {
            val s = runCatching {
                val counts = learnDao.counts()
                withContext(Dispatchers.Default) { CorrectionMemory.suggest(r, counts) }
            }.getOrDefault(emptyMap())
            if (reading === r) suggestions = s.mapKeys { (f, _) -> Slot.valueOf(f.name) }
        }
    }

    /** "Type it": nothing read, every entry waits for the user. */
    fun typeIt() {
        scanBitmap = null
        parsed = null
        reading = null
        suggestions = emptyMap()
        resetSlots(null)
    }

    // ---------------- Confirm ----------------

    val slots = mutableStateListOf<SlotState>()
    private val history = ArrayList<List<SlotState>>()
    var canUndo by mutableStateOf(false)
        private set
    var selected by mutableStateOf(Slot.Carat)

    private fun resetSlots(p: ParsedPaper?) {
        fun read(f: Field): SlotState {
            val found = p?.found?.get(f)
            val e: Entry<Long> = if (found != null) Entry.Value(found.value) else Entry.NotRead
            return SlotState(e, e, found?.box)
        }
        val photo: Entry<Long> = when (p?.photo) { true -> Entry.Value(1L); false -> Entry.Value(0L); null -> Entry.NotRead }
        // Gold price: typed by the user. The sample starts at 10,000; a real paper gets the price
        // typed earlier today, if any. An older price is only offered on the Confirm screen.
        val price: Entry<Long> = when {
            isSample -> if (p != null) Entry.Value(Sample.paper.pricePerGram!!.toLong()) else Entry.NotRead
            else -> savedPrice?.fillOn(today())?.let { Entry.Value(it) } ?: Entry.NotRead
        }
        slots.clear()
        slots.addAll(
            listOf(
                read(Field.Carat), read(Field.Gross), read(Field.Stones), read(Field.Net), read(Field.Loan),
                SlotState(photo, photo, null), SlotState(price, Entry.NotRead, null),
            ),
        )
        history.clear()
        canUndo = false
        selected = Slot.entries.firstOrNull { slots[it.ordinal].entry == Entry.NotRead && it != Slot.Price } ?: Slot.Carat
    }

    fun setSlot(s: Slot, e: Entry<Long>) {
        if (slots.size <= s.ordinal || slots[s.ordinal].entry == e) return
        history.add(slots.toList())
        slots[s.ordinal] = slots[s.ordinal].copy(entry = e)
        canUndo = true
        if (s == Slot.Price && !isSample && e is Entry.Value) rememberPrice(e.value)
    }

    fun undo() {
        val last = history.removeLastOrNull() ?: return
        slots.clear()
        slots.addAll(last)
        canUndo = history.isNotEmpty()
    }

    fun firstPending(): Slot? = Slot.entries.firstOrNull { it != Slot.Price && slots.getOrNull(it.ordinal)?.entry == Entry.NotRead }

    fun paper(): Paper {
        fun e(s: Slot) = slots[s.ordinal].entry
        fun int(s: Slot): Entry<Int> = when (val x = e(s)) { is Entry.Value -> Entry.Value(x.value.toInt()); Entry.CantRead -> Entry.CantRead; Entry.NotOnPaper -> Entry.NotOnPaper; Entry.NotRead -> Entry.NotRead }
        val photo: Entry<Boolean> = when (val x = e(Slot.Photo)) { is Entry.Value -> Entry.Value(x.value == 1L); Entry.CantRead -> Entry.CantRead; Entry.NotOnPaper -> Entry.NotOnPaper; Entry.NotRead -> Entry.NotRead }
        return Paper(
            carat = int(Slot.Carat), grossMg = int(Slot.Gross), stonesMg = int(Slot.Stones), netMg = int(Slot.Net),
            loanRupees = e(Slot.Loan), photo = photo,
            pricePerGram = (e(Slot.Price) as? Entry.Value)?.value?.toInt(),
        )
    }

    // ---------------- Result ----------------

    var outcome by mutableStateOf<Outcome?>(null)
        private set
    var outcomeRecord by mutableStateOf<HomeRecord?>(null)
        private set
    var outcomePaper by mutableStateOf<Paper?>(null)
        private set

    /** Nothing is checked until the user confirms what was read. */
    fun confirm() {
        val p = paper()
        val r = if (isSample) Sample.record else record.value?.toHomeRecord()
        outcomeRecord = r
        outcomePaper = p
        outcome = Checks.run(r, p)
        learnFromCorrections()
    }

    /** What the person confirmed teaches the app, once per paper read. Only on this phone. */
    private fun learnFromCorrections() {
        val r = reading ?: return
        if (isSample || learnedFrom === r) return
        learnedFrom = r
        val confirmed = Field.entries.associateWith { f -> (slots.getOrNull(Slot.valueOf(f.name).ordinal)?.entry as? Entry.Value)?.value }
        val rules = runCatching { CorrectionMemory.learn(r, confirmed) }.getOrDefault(emptySet())
        if (rules.isNotEmpty()) viewModelScope.launch { runCatching { learnDao.saw(rules, System.currentTimeMillis()) } }
    }

    // ---------------- Scanning helpers ----------------


}

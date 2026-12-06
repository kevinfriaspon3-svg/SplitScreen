package com.ipn.upiicsa.splitscreen

import android.app.Application
import android.content.Context
import android.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SplitterUiState(
    val timeMillis: Long = 0L,
    val splits: List<SplitItem> = emptyList(),
    val isRunning: Boolean = false,
    val isFinished: Boolean = false,
    val isNewPB: Boolean = false,
    val currentDeltaColor: Int = Color.BLACK,
    val categoryHeaderName: String = "Categoría Principal - Any%"
)

class SplitterViewModel(application: Application) : AndroidViewModel(application) {

    private val sharedPrefs = application.getSharedPreferences("splitter_prefs", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(SplitterUiState())
    val uiState: StateFlow<SplitterUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var startTimeMillis: Long = 0L

    init {
        loadSplits()
    }

    fun loadSplits() {
        val catName = sharedPrefs.getString("active_category_name", "Categoría Principal") ?: "Categoría Principal"
        val subName = sharedPrefs.getString("active_subcategory_name", "Any%") ?: "Any%"
        val header = "$catName - $subName"

        val saved = sharedPrefs.getString("saved_splits", null)
        val splits = if (!saved.isNullOrEmpty()) {
            try {
                saved.split("|||").mapNotNull { itemStr ->
                    val parts = itemStr.split(":::")
                    if (parts.size >= 3) {
                        SplitItem(
                            id = parts[0].toInt(),
                            name = parts[1],
                            targetTimeMillis = parts[2].toLong()
                        )
                    } else null
                }.ifEmpty { getDefaultSplits() }
            } catch (e: Exception) {
                getDefaultSplits()
            }
        } else {
            getDefaultSplits()
        }

        // Marcar el primero como current
        val initializedSplits = splits.mapIndexed { index, item ->
            item.copy(isCurrent = index == 0, isCompleted = false, achievedTimeMillis = null, deltaMillis = null)
        }
        _uiState.update {
            it.copy(
                splits = initializedSplits,
                categoryHeaderName = header
            )
        }
    }

    private fun saveSplits() {
        val splits = _uiState.value.splits
        val serialized = splits.joinToString("|||") { "${it.id}:::${it.name}:::${it.targetTimeMillis}" }
        sharedPrefs.edit().putString("saved_splits", serialized).apply()
    }

    private fun getDefaultSplits(): List<SplitItem> {
        return listOf(
            SplitItem(1, "Nivel 1", 30000L),
            SplitItem(2, "Nivel 2", 70000L),
            SplitItem(3, "Jefe Final", 120000L)
        )
    }

    fun resetRun() {
        timerJob?.cancel()
        startTimeMillis = 0L
        val resetSplits = _uiState.value.splits.mapIndexed { index, item ->
            item.copy(
                achievedTimeMillis = null,
                deltaMillis = null,
                isCurrent = index == 0,
                isCompleted = false
            )
        }
        _uiState.update {
            it.copy(
                timeMillis = 0L,
                splits = resetSplits,
                isRunning = false,
                isFinished = false,
                currentDeltaColor = Color.BLACK
            )
        }
    }

    fun handleSplitAction() {
        val state = _uiState.value
        if (state.isFinished) return

        if (!state.isRunning) {
            startTimeMillis = System.currentTimeMillis() - state.timeMillis
            startTimer()
            _uiState.update { it.copy(isRunning = true) }
        } else {
            performSplit()
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                val elapsed = System.currentTimeMillis() - startTimeMillis
                _uiState.update { it.copy(timeMillis = elapsed) }
                delay(10)
            }
        }
    }

    private fun performSplit() {
        val state = _uiState.value
        val splits = state.splits.toMutableList()
        val currentIndex = splits.indexOfFirst { it.isCurrent }

        if (currentIndex == -1) return

        val currentSplit = splits[currentIndex]
        val achievedTime = state.timeMillis
        val delta = achievedTime - currentSplit.targetTimeMillis

        // Vibrar si el tiempo del split rebase la marca establecida (delta > 0 / más lento)
        if (delta > 0) {
            val context = getApplication<Application>()
            val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? android.os.VibratorManager
                vibratorManager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                vibrator?.vibrate(android.os.VibrationEffect.createOneShot(400, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(400)
            }
        }

        splits[currentIndex] = currentSplit.copy(
            achievedTimeMillis = achievedTime,
            deltaMillis = delta,
            isCurrent = false,
            isCompleted = true
        )

        val nextIndex = currentIndex + 1
        val isFinished = nextIndex >= splits.size
        val isNewPB = isFinished && delta <= 0

        if (!isFinished) {
            splits[nextIndex] = splits[nextIndex].copy(isCurrent = true)
        } else {
            timerJob?.cancel()
        }

        val deltaColor = if (delta <= 0) Color.parseColor("#4CAF50") else Color.RED

        _uiState.update {
            it.copy(
                splits = splits,
                isFinished = isFinished,
                isRunning = !isFinished,
                isNewPB = isNewPB,
                currentDeltaColor = deltaColor
            )
        }
    }

    fun saveAsNewPB() {
        val state = _uiState.value
        if (!state.isFinished) return

        val updatedSplits = state.splits.mapIndexed { index, split ->
            val newTarget = split.achievedTimeMillis ?: split.targetTimeMillis
            split.copy(
                targetTimeMillis = newTarget,
                achievedTimeMillis = null,
                deltaMillis = null,
                isCompleted = false,
                isCurrent = index == 0
            )
        }

        val splitsSerialized = updatedSplits.joinToString("|||") { "${it.id}:::${it.name}:::${it.targetTimeMillis}" }
        sharedPrefs.edit().putString("saved_splits", splitsSerialized).apply()

        updateActiveSubcategorySplitsInPrefs(updatedSplits)

        _uiState.update {
            it.copy(
                timeMillis = 0L,
                splits = updatedSplits,
                isRunning = false,
                isFinished = false,
                isNewPB = false,
                currentDeltaColor = Color.BLACK
            )
        }
    }

    private fun updateActiveSubcategorySplitsInPrefs(newSplits: List<SplitItem>) {
        val catName = sharedPrefs.getString("active_category_name", null) ?: return
        val subName = sharedPrefs.getString("active_subcategory_name", null) ?: return

        val saved = sharedPrefs.getString("saved_categories", null) ?: return
        try {
            val catStrs = saved.split("|||")
            val updatedCats = catStrs.map { catStr ->
                val parts = catStr.split(":::")
                if (parts.size >= 2 && parts[1] == catName) {
                    val subStrs = if (parts.size >= 3) parts[2].split("###") else emptyList()
                    val updatedSubs = subStrs.map { subStr ->
                        val subParts = subStr.split("---")
                        if (subParts.size >= 2 && subParts[1] == subName) {
                            val subId = subParts[0]
                            val newSplitsStr = newSplits.joinToString(",,, ") { "${it.id}::${it.name}::${it.targetTimeMillis}" }
                            "$subId---$subName---$newSplitsStr"
                        } else {
                            subStr
                        }
                    }
                    val newSubsStr = updatedSubs.joinToString("###")
                    "${parts[0]}:::${parts[1]}:::$newSubsStr"
                } else {
                    catStr
                }
            }
            sharedPrefs.edit().putString("saved_categories", updatedCats.joinToString("|||")).apply()
        } catch (_: Exception) {}
    }

    fun pauseResumeRun() {
        val state = _uiState.value
        if (state.timeMillis == 0L || state.isFinished) return

        if (state.isRunning) {
            timerJob?.cancel()
            _uiState.update { it.copy(isRunning = false) }
        } else {
            startTimeMillis = System.currentTimeMillis() - state.timeMillis
            startTimer()
            _uiState.update { it.copy(isRunning = true) }
        }
    }

    fun undoSplit() {
        val state = _uiState.value
        if (state.isFinished) return
        val splits = state.splits.toMutableList()
        val lastCompletedIndex = splits.indexOfLast { it.isCompleted }

        if (lastCompletedIndex == -1) {
            return
        }

        val currentIndex = splits.indexOfFirst { it.isCurrent }
        if (currentIndex != -1) {
            splits[currentIndex] = splits[currentIndex].copy(isCurrent = false)
        }

        val targetSplit = splits[lastCompletedIndex]
        splits[lastCompletedIndex] = targetSplit.copy(
            achievedTimeMillis = null,
            deltaMillis = null,
            isCurrent = true,
            isCompleted = false
        )

        _uiState.update {
            it.copy(
                splits = splits,
                isFinished = false
            )
        }
    }

    enum class UpdateResult {
        SUCCESS,
        LESS_THAN_PREVIOUS,
        GREATER_THAN_NEXT
    }

    fun updateSplit(index: Int, newName: String, newTargetMillis: Long): UpdateResult {
        val state = _uiState.value
        if (state.isRunning) return UpdateResult.LESS_THAN_PREVIOUS
        val splits = state.splits.toMutableList()
        if (index !in splits.indices) return UpdateResult.LESS_THAN_PREVIOUS

        if (index > 0 && newTargetMillis < splits[index - 1].targetTimeMillis) {
            return UpdateResult.LESS_THAN_PREVIOUS
        }
        if (index < splits.size - 1 && newTargetMillis > splits[index + 1].targetTimeMillis) {
            return UpdateResult.GREATER_THAN_NEXT
        }

        splits[index] = splits[index].copy(
            name = newName,
            targetTimeMillis = newTargetMillis
        )
        _uiState.update { it.copy(splits = splits) }
        saveSplits()
        return UpdateResult.SUCCESS
    }

    fun addSplit(): Int {
        val state = _uiState.value
        if (state.isRunning) return -1
        val splits = state.splits.toMutableList()
        val lastTarget = splits.lastOrNull()?.targetTimeMillis ?: 0L
        val newTarget = lastTarget + 30000L
        val newId = (splits.maxOfOrNull { it.id } ?: 0) + 1
        val newName = "Split $newId"

        val hasCurrent = splits.any { it.isCurrent }
        val newItem = SplitItem(newId, newName, newTarget, isCurrent = !hasCurrent && splits.isEmpty())

        splits.add(newItem)
        _uiState.update { it.copy(splits = splits) }
        saveSplits()
        return splits.lastIndex
    }

    fun deleteSplit(index: Int): Boolean {
        val state = _uiState.value
        if (state.isRunning) return false
        val splits = state.splits.toMutableList()
        if (splits.size <= 1) return false

        if (index in splits.indices) {
            val wasCurrent = splits[index].isCurrent
            splits.removeAt(index)

            if (wasCurrent) {
                val newCurrentIndex = minOf(index, splits.size - 1)
                splits[newCurrentIndex] = splits[newCurrentIndex].copy(isCurrent = true)
            }

            _uiState.update { it.copy(splits = splits) }
            saveSplits()
            return true
        }
        return false
    }
}

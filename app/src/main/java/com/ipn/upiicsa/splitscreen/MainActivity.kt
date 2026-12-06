package com.ipn.upiicsa.splitscreen

import android.annotation.SuppressLint
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.ipn.upiicsa.splitscreen.databinding.ActivityMainBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: SplitterViewModel by viewModels()
    private lateinit var splitAdapter: SplitAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setupRecyclerView()
        setupListeners()
        observeViewModel()
    }

    private fun setupRecyclerView() {
        splitAdapter = SplitAdapter(emptyList()) { position ->
            val currentState = viewModel.uiState.value
            if (currentState.isRunning) {
                return@SplitAdapter
            }
            val split = currentState.splits.getOrNull(position) ?: return@SplitAdapter
            showEditSplitDialog(position, split)
        }
        binding.rvSplits.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = splitAdapter
        }
    }

    private fun showEditSplitDialog(position: Int, split: SplitItem) {
        val builder = android.app.AlertDialog.Builder(this)
        builder.setTitle("Editar Split")

        val dialogView = layoutInflater.inflate(R.layout.dialog_edit_split, null)
        builder.setView(dialogView)

        val inputName = dialogView.findViewById<android.widget.EditText>(R.id.etEditSplitName)
        val npHours = dialogView.findViewById<android.widget.NumberPicker>(R.id.npHours)
        val npMinutes = dialogView.findViewById<android.widget.NumberPicker>(R.id.npMinutes)
        val npSeconds = dialogView.findViewById<android.widget.NumberPicker>(R.id.npSeconds)

        inputName.setText(split.name)

        val totalSeconds = split.targetTimeMillis / 1000
        val hours = (totalSeconds / 3600).toInt()
        val minutes = ((totalSeconds % 3600) / 60).toInt()
        val seconds = (totalSeconds % 60).toInt()

        npHours.minValue = 0
        npHours.maxValue = 23
        npHours.value = hours

        npMinutes.minValue = 0
        npMinutes.maxValue = 59
        npMinutes.value = minutes

        npSeconds.minValue = 0
        npSeconds.maxValue = 59
        npSeconds.value = seconds

        builder.setPositiveButton("Guardar") { _, _ ->
            val newName = inputName.text.toString().ifEmpty { split.name }
            val h = npHours.value
            val m = npMinutes.value
            val s = npSeconds.value
            val newMillis = ((h * 3600L) + (m * 60L) + s) * 1000L
            val result = viewModel.updateSplit(position, newName, newMillis)
            when (result) {
                SplitterViewModel.UpdateResult.SUCCESS -> {}
                SplitterViewModel.UpdateResult.LESS_THAN_PREVIOUS -> {
                    android.widget.Toast.makeText(
                        this,
                        "El tiempo no puede ser menor al split anterior.",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
                SplitterViewModel.UpdateResult.GREATER_THAN_NEXT -> {
                    android.widget.Toast.makeText(
                        this,
                        "El tiempo no puede ser mayor al split siguiente.",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        builder.setNegativeButton("Cancelar", null)
        builder.setNeutralButton("Borrar") { _, _ ->
            val deleted = viewModel.deleteSplit(position)
            if (!deleted) {
                android.widget.Toast.makeText(
                    this,
                    "No se puede borrar el único split restante.",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
        builder.show()
    }

    private fun showResetConfirmationDialog() {
        android.app.AlertDialog.Builder(this)
            .setTitle("Reiniciar Run")
            .setMessage("¿Estás seguro de reiniciar?")
            .setPositiveButton("Sí") { _, _ ->
                viewModel.resetRun()
            }
            .setNegativeButton("No", null)
            .show()
    }

    private fun setupListeners() {
        binding.tvCategoryHeader.setOnClickListener {
            val intent = android.content.Intent(this, CategoriesActivity::class.java)
            startActivity(intent)
        }

        binding.btnSplit.setOnClickListener {
            viewModel.handleSplitAction()
        }

        binding.btnSavePB.setOnClickListener {
            viewModel.saveAsNewPB()
            android.widget.Toast.makeText(this, "¡Nueva marca guardada exitosamente!", android.widget.Toast.LENGTH_SHORT).show()
        }

        binding.btnReset.setOnClickListener {
            showResetConfirmationDialog()
        }

        binding.btnPause.setOnClickListener {
            viewModel.pauseResumeRun()
        }

        binding.btnUndo.setOnClickListener {
            viewModel.undoSplit()
        }

        binding.btnAddSplit.setOnClickListener {
            viewModel.addSplit()
        }

        binding.btnAddSplit.setOnLongClickListener {
            val newIndex = viewModel.addSplit()
            if (newIndex != -1) {
                val split = viewModel.uiState.value.splits.getOrNull(newIndex)
                if (split != null) {
                    showEditSplitDialog(newIndex, split)
                }
            }
            true
        }

        binding.btnMicToggle.setOnCheckedChangeListener { _, isChecked ->
            toggleMicListening(isChecked)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadSplits()
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collectLatest { state ->
                    val isDark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES

                    // Actualizar encabezado de categoría
                    binding.tvCategoryHeader.text = "${state.categoryHeaderName} ▼"
                    binding.tvCategoryHeader.setTextColor(if (isDark) android.graphics.Color.LTGRAY else android.graphics.Color.DKGRAY)

                    // Actualizar cronómetro principal
                    binding.tvMainTimer.text = formatTime(state.timeMillis)
                    if (state.currentDeltaColor == 0 || state.currentDeltaColor == android.graphics.Color.BLACK) {
                        binding.tvMainTimer.setTextColor(if (isDark) android.graphics.Color.WHITE else android.graphics.Color.BLACK)
                    } else {
                        binding.tvMainTimer.setTextColor(state.currentDeltaColor)
                    }

                    // Actualizar lista de splits
                    splitAdapter.updateSplits(state.splits)

                    // Bloquear y desvanecer botón + durante la run
                    binding.btnAddSplit.isEnabled = !state.isRunning
                    binding.btnAddSplit.alpha = if (state.isRunning) 0.5f else 1.0f

                    // Deshabilitar pausa y deshacer si la run ha terminado
                    binding.btnPause.isEnabled = !state.isFinished
                    binding.btnPause.alpha = if (state.isFinished) 0.5f else 1.0f
                    binding.btnUndo.isEnabled = !state.isFinished
                    binding.btnUndo.alpha = if (state.isFinished) 0.5f else 1.0f

                    // Mostrar u ocultar botón Guardar Marca
                    binding.btnSavePB.visibility = if (state.isFinished && state.isNewPB) android.view.View.VISIBLE else android.view.View.GONE

                    // Actualizar texto del botón principal
                    if (!state.isRunning && state.timeMillis == 0L) {
                        binding.btnSplit.text = "Start"
                    } else if (state.isFinished) {
                        binding.btnSplit.text = "Finished"
                    } else {
                        binding.btnSplit.text = "Split"
                    }
                }
            }
        }
    }

    private fun formatTime(millis: Long): String {
        val totalSeconds = millis / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        val millisPart = (millis % 1000) / 10

        return if (hours > 0) {
            String.format(Locale.getDefault(), "%d:%02d:%02d.%02d", hours, minutes, seconds, millisPart)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d.%02d", minutes, seconds, millisPart)
        }
    }

    private var audioRecord: android.media.AudioRecord? = null
    private var isListeningMic = false
    private var micRecordingJob: kotlinx.coroutines.Job? = null
    private val RECORD_AUDIO_PERMISSION_CODE = 101

    private fun toggleMicListening(enabled: Boolean) {
        if (enabled) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.RECORD_AUDIO
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                androidx.core.app.ActivityCompat.requestPermissions(
                    this,
                    arrayOf(android.Manifest.permission.RECORD_AUDIO),
                    RECORD_AUDIO_PERMISSION_CODE
                )
                binding.btnMicToggle.isChecked = false
                return
            }
            startMicListening()
        } else {
            stopMicListening()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startMicListening() {
        if (isListeningMic) return
        val sampleRate = 44100
        val channelConfig = android.media.AudioFormat.CHANNEL_IN_MONO
        val audioFormat = android.media.AudioFormat.ENCODING_PCM_16BIT
        val minBufferSize = android.media.AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)

        if (minBufferSize == android.media.AudioRecord.ERROR || minBufferSize == android.media.AudioRecord.ERROR_BAD_VALUE) {
            return
        }

        try {
            audioRecord = android.media.AudioRecord(
                android.media.MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                audioFormat,
                maxOf(minBufferSize, 2048)
            )
            audioRecord?.startRecording()
            isListeningMic = true

            micRecordingJob = lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                val buffer = ShortArray(1024)
                var lastTriggerTime = 0L
                val clapThreshold = 25000
                val debounceMillis = 600L

                while (isListeningMic) {
                    val readSize = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                    if (readSize > 0) {
                        var maxAmplitude = 0
                        for (i in 0 until readSize) {
                            val amplitude = kotlin.math.abs(buffer[i].toInt())
                            if (amplitude > maxAmplitude) {
                                maxAmplitude = amplitude
                            }
                        }

                        if (maxAmplitude > clapThreshold) {
                            val currentTime = System.currentTimeMillis()
                            if (currentTime - lastTriggerTime > debounceMillis) {
                                lastTriggerTime = currentTime
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    viewModel.handleSplitAction()
                                    val vibrator = getSystemService(android.os.Vibrator::class.java)
                                    vibrator?.vibrate(android.os.VibrationEffect.createOneShot(100, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                                }
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
            isListeningMic = false
            audioRecord?.release()
            audioRecord = null
        }
    }

    private fun stopMicListening() {
        isListeningMic = false
        micRecordingJob?.cancel()
        micRecordingJob = null
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (_: Exception) {
            // ignore
        }
        audioRecord = null
    }

    override fun onDestroy() {
        super.onDestroy()
        stopMicListening()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == RECORD_AUDIO_PERMISSION_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                binding.btnMicToggle.isChecked = true
                startMicListening()
            } else {
                android.widget.Toast.makeText(
                    this,
                    "Se requiere permiso de micrófono para detectar aplausos.",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
}

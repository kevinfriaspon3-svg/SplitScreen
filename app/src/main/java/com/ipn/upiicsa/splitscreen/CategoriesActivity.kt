package com.ipn.upiicsa.splitscreen

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.util.Collections
import java.util.UUID

class CategoriesActivity : AppCompatActivity() {

    private lateinit var rvCategories: RecyclerView
    private lateinit var etSearchCategory: EditText
    private lateinit var fabAddCategory: FloatingActionButton

    private lateinit var categoryAdapter: CategoryAdapter
    private val masterCategories = mutableListOf<CategoryItem>()
    private val displayedCategories = mutableListOf<CategoryItem>()
    private val sharedPrefs by lazy { getSharedPreferences("splitter_prefs", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_categories)

        rvCategories = findViewById(R.id.rvCategories)
        etSearchCategory = findViewById(R.id.etSearchCategory)
        fabAddCategory = findViewById(R.id.fabAddCategory)

        setupRecyclerView()
        setupSearch()
        setupListeners()
        loadCategories()
    }

    private fun setupRecyclerView() {
        val touchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0
        ) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                val fromPos = viewHolder.bindingAdapterPosition
                val toPos = target.bindingAdapterPosition

                val fromCategory = displayedCategories[fromPos]
                val toCategory = displayedCategories[toPos]

                val masterFromPos = masterCategories.indexOfFirst { it.id == fromCategory.id }
                val masterToPos = masterCategories.indexOfFirst { it.id == toCategory.id }

                if (masterFromPos != -1 && masterToPos != -1) {
                    Collections.swap(masterCategories, masterFromPos, masterToPos)
                    Collections.swap(displayedCategories, fromPos, toPos)
                    categoryAdapter.notifyItemMoved(fromPos, toPos)
                    saveCategories()
                }
                return true
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {}
        })

        categoryAdapter = CategoryAdapter(
            categories = displayedCategories,
            onItemClick = { position ->
                val category = displayedCategories[position]
                val intent = Intent(this, SubcategoriesActivity::class.java).apply {
                    putExtra("category_id", category.id)
                    putExtra("category_name", category.name)
                }
                startActivity(intent)
            },
            onItemLongClick = { position ->
                val category = displayedCategories[position]
                val masterIndex = masterCategories.indexOfFirst { it.id == category.id }
                if (masterIndex != -1) {
                    showCategoryOptionsDialog(masterIndex)
                }
            },
            onStartDrag = { holder ->
                touchHelper.startDrag(holder)
            }
        )

        rvCategories.apply {
            layoutManager = LinearLayoutManager(this@CategoriesActivity)
            adapter = categoryAdapter
        }

        touchHelper.attachToRecyclerView(rvCategories)
    }

    private fun setupSearch() {
        etSearchCategory.doAfterTextChanged { text ->
            filterCategories(text?.toString() ?: "")
        }
    }

    private fun filterCategories(query: String) {
        displayedCategories.clear()
        if (query.isBlank()) {
            displayedCategories.addAll(masterCategories)
        } else {
            val lowerQuery = query.lowercase()
            displayedCategories.addAll(masterCategories.filter { it.name.lowercase().contains(lowerQuery) })
        }
        categoryAdapter.updateCategories(displayedCategories)
    }

    private fun setupListeners() {
        fabAddCategory.setOnClickListener {
            showAddCategoryDialog()
        }
    }

    private fun loadCategories() {
        masterCategories.clear()
        val saved = sharedPrefs.getString("saved_categories", null)
        if (!saved.isNullOrEmpty()) {
            try {
                val catStrs = saved.split("|||")
                for (catStr in catStrs) {
                    val parts = catStr.split(":::")
                    if (parts.size >= 2) {
                        val id = parts[0]
                        val name = parts[1]
                        val subStrs = if (parts.size >= 3) parts[2].split("###") else emptyList()
                        val subcategories = mutableListOf<SubcategoryItem>()
                        for (subStr in subStrs) {
                            val subParts = subStr.split("---")
                            if (subParts.size >= 2) {
                                val subId = subParts[0]
                                val subName = subParts[1]
                                val splitsStr = if (subParts.size >= 3) subParts[2] else ""
                                val splits = splitsStr.split(",,, ").mapNotNull { splitStr ->
                                    val sParts = splitStr.split("::")
                                    if (sParts.size >= 3) {
                                        SplitItem(
                                            id = sParts[0].toInt(),
                                            name = sParts[1],
                                            targetTimeMillis = sParts[2].toLong()
                                        )
                                    } else null
                                }
                                subcategories.add(SubcategoryItem(subId, subName, splits))
                            }
                        }
                        masterCategories.add(CategoryItem(id, name, subcategories))
                    }
                }
            } catch (_: Exception) {}
        }

        if (masterCategories.isEmpty()) {
            val defaultSplits = listOf(
                SplitItem(1, "Nivel 1", 30000L),
                SplitItem(2, "Nivel 2", 70000L),
                SplitItem(3, "Jefe Final", 120000L)
            )
            val defaultSub = SubcategoryItem(UUID.randomUUID().toString(), "Any% Glitchless", defaultSplits)
            masterCategories.add(CategoryItem(UUID.randomUUID().toString(), "Categoría Principal", listOf(defaultSub)))
            saveCategories()
        }

        filterCategories(etSearchCategory.text.toString())
    }

    private fun saveCategories() {
        val serialized = masterCategories.joinToString("|||") { cat ->
            val subsSerialized = cat.subcategories.joinToString("###") { sub ->
                val splitsSerialized = sub.splits.joinToString(",,, ") { "${it.id}::${it.name}::${it.targetTimeMillis}" }
                "${sub.id}---${sub.name}---$splitsSerialized"
            }
            "${cat.id}:::${cat.name}:::$subsSerialized"
        }
        sharedPrefs.edit().putString("saved_categories", serialized).apply()
    }

    private fun showAddCategoryDialog() {
        val input = EditText(this).apply {
            hint = "Nombre de la categoría (ej. Super Mario 64)"
        }
        AlertDialog.Builder(this)
            .setTitle("Nueva Categoría")
            .setView(input)
            .setPositiveButton("Crear") { _, _ ->
                val name = input.text.toString().ifEmpty { "Nueva Categoría" }
                val defaultSplits = listOf(
                    SplitItem(1, "Split 1", 30000L),
                    SplitItem(2, "Split 2", 60000L)
                )
                val defaultSub = SubcategoryItem(UUID.randomUUID().toString(), "Any%", defaultSplits)
                masterCategories.add(CategoryItem(UUID.randomUUID().toString(), name, listOf(defaultSub)))
                saveCategories()
                filterCategories(etSearchCategory.text.toString())
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showCategoryOptionsDialog(masterPosition: Int) {
        val category = masterCategories[masterPosition]
        val options = arrayOf("Editar nombre", "Borrar")
        AlertDialog.Builder(this)
            .setTitle(category.name)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showEditCategoryDialog(masterPosition)
                    1 -> deleteCategory(masterPosition)
                }
            }
            .show()
    }

    private fun showEditCategoryDialog(masterPosition: Int) {
        val category = masterCategories[masterPosition]
        val input = EditText(this).apply {
            setText(category.name)
        }
        AlertDialog.Builder(this)
            .setTitle("Editar Categoría")
            .setView(input)
            .setPositiveButton("Guardar") { _, _ ->
                val newName = input.text.toString().ifEmpty { category.name }
                masterCategories[masterPosition] = category.copy(name = newName)
                saveCategories()
                filterCategories(etSearchCategory.text.toString())
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun deleteCategory(masterPosition: Int) {
        if (masterCategories.size <= 1) {
            Toast.makeText(this, "Debe existir al menos una categoría.", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Borrar Categoría")
            .setMessage("¿Estás seguro de eliminar '${masterCategories[masterPosition].name}'?")
            .setPositiveButton("Sí") { _, _ ->
                masterCategories.removeAt(masterPosition)
                saveCategories()
                filterCategories(etSearchCategory.text.toString())
            }
            .setNegativeButton("No", null)
            .show()
    }
}

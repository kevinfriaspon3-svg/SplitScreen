package com.ipn.upiicsa.splitscreen

import android.app.AlertDialog
import android.os.Bundle
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.util.Collections
import java.util.UUID

class SubcategoriesActivity : AppCompatActivity() {

    private lateinit var tvCategoryTitle: TextView
    private lateinit var rvSubcategories: RecyclerView
    private lateinit var etSearchSubcategory: EditText
    private lateinit var fabAddSubcategory: FloatingActionButton

    private lateinit var subcategoryAdapter: SubcategoryAdapter
    private val masterSubcategories = mutableListOf<SubcategoryItem>()
    private val displayedSubcategories = mutableListOf<SubcategoryItem>()
    private val sharedPrefs by lazy { getSharedPreferences("splitter_prefs", MODE_PRIVATE) }
    private var categoryId: String = ""
    private var categoryName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_subcategories)

        tvCategoryTitle = findViewById(R.id.tvCategoryTitle)
        rvSubcategories = findViewById(R.id.rvSubcategories)
        etSearchSubcategory = findViewById(R.id.etSearchSubcategory)
        fabAddSubcategory = findViewById(R.id.fabAddSubcategory)

        categoryId = intent.getStringExtra("category_id") ?: ""
        categoryName = intent.getStringExtra("category_name") ?: "Categoría"
        tvCategoryTitle.text = categoryName

        setupRecyclerView()
        setupSearch()
        setupListeners()
        loadSubcategories()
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

                val fromSub = displayedSubcategories[fromPos]
                val toSub = displayedSubcategories[toPos]

                val masterFromPos = masterSubcategories.indexOfFirst { it.id == fromSub.id }
                val masterToPos = masterSubcategories.indexOfFirst { it.id == toSub.id }

                if (masterFromPos != -1 && masterToPos != -1) {
                    Collections.swap(masterSubcategories, masterFromPos, masterToPos)
                    Collections.swap(displayedSubcategories, fromPos, toPos)
                    subcategoryAdapter.notifyItemMoved(fromPos, toPos)
                    saveCategories()
                }
                return true
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {}
        })

        subcategoryAdapter = SubcategoryAdapter(
            subcategories = displayedSubcategories,
            onItemClick = { position ->
                val sub = displayedSubcategories[position]
                selectActiveSubcategory(sub)
            },
            onItemLongClick = { position ->
                val sub = displayedSubcategories[position]
                val masterIndex = masterSubcategories.indexOfFirst { it.id == sub.id }
                if (masterIndex != -1) {
                    showSubcategoryOptionsDialog(masterIndex)
                }
            },
            onStartDrag = { holder ->
                touchHelper.startDrag(holder)
            }
        )

        rvSubcategories.apply {
            layoutManager = LinearLayoutManager(this@SubcategoriesActivity)
            adapter = subcategoryAdapter
        }

        touchHelper.attachToRecyclerView(rvSubcategories)
    }

    private fun selectActiveSubcategory(sub: SubcategoryItem) {
        val splitsSerialized = sub.splits.joinToString("|||") { "${it.id}:::${it.name}:::${it.targetTimeMillis}" }
        sharedPrefs.edit()
            .putString("active_category_name", categoryName)
            .putString("active_subcategory_name", sub.name)
            .putString("saved_splits", splitsSerialized)
            .apply()

        Toast.makeText(this, "Seleccionada: $categoryName - ${sub.name}", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun setupSearch() {
        etSearchSubcategory.doAfterTextChanged { text ->
            filterSubcategories(text?.toString() ?: "")
        }
    }

    private fun filterSubcategories(query: String) {
        displayedSubcategories.clear()
        if (query.isBlank()) {
            displayedSubcategories.addAll(masterSubcategories)
        } else {
            val lowerQuery = query.lowercase()
            displayedSubcategories.addAll(masterSubcategories.filter { it.name.lowercase().contains(lowerQuery) })
        }
        subcategoryAdapter.updateSubcategories(displayedSubcategories)
    }

    private fun setupListeners() {
        fabAddSubcategory.setOnClickListener {
            showAddSubcategoryDialog()
        }
    }

    private fun loadSubcategories() {
        val allCategories = loadAllCategoriesFromPrefs()
        val currentCategory = allCategories.find { it.id == categoryId }

        masterSubcategories.clear()
        if (currentCategory != null) {
            masterSubcategories.addAll(currentCategory.subcategories)
        }

        if (masterSubcategories.isEmpty()) {
            val defaultSplits = listOf(
                SplitItem(1, "Nivel 1", 30000L),
                SplitItem(2, "Nivel 2", 70000L),
                SplitItem(3, "Jefe Final", 120000L)
            )
            masterSubcategories.add(SubcategoryItem(UUID.randomUUID().toString(), "Any% Glitchless", defaultSplits))
            saveCategories()
        }

        filterSubcategories(etSearchSubcategory.text.toString())
    }

    private fun loadAllCategoriesFromPrefs(): MutableList<CategoryItem> {
        val list = mutableListOf<CategoryItem>()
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
                        list.add(CategoryItem(id, name, subcategories))
                    }
                }
            } catch (_: Exception) {}
        }
        return list
    }

    private fun saveCategories() {
        val allCategories = loadAllCategoriesFromPrefs()
        val index = allCategories.indexOfFirst { it.id == categoryId }
        val updatedCategory = CategoryItem(categoryId, categoryName, masterSubcategories.toList())
        if (index != -1) {
            allCategories[index] = updatedCategory
        } else {
            allCategories.add(updatedCategory)
        }

        val serialized = allCategories.joinToString("|||") { cat ->
            val subsSerialized = cat.subcategories.joinToString("###") { sub ->
                val splitsSerialized = sub.splits.joinToString(",,, ") { "${it.id}::${it.name}::${it.targetTimeMillis}" }
                "${sub.id}---${sub.name}---$splitsSerialized"
            }
            "${cat.id}:::${cat.name}:::$subsSerialized"
        }
        sharedPrefs.edit().putString("saved_categories", serialized).apply()
    }

    private fun showAddSubcategoryDialog() {
        val input = EditText(this).apply {
            hint = "Nombre de la subcategoría"
        }
        AlertDialog.Builder(this)
            .setTitle("Nueva Subcategoría")
            .setView(input)
            .setPositiveButton("Crear") { _, _ ->
                val name = input.text.toString().ifEmpty { "Nueva Subcategoría" }
                val defaultSplits = listOf(
                    SplitItem(1, "Split 1", 30000L),
                    SplitItem(2, "Split 2", 60000L)
                )
                masterSubcategories.add(SubcategoryItem(UUID.randomUUID().toString(), name, defaultSplits))
                saveCategories()
                filterSubcategories(etSearchSubcategory.text.toString())
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showSubcategoryOptionsDialog(masterPosition: Int) {
        val subcategory = masterSubcategories[masterPosition]
        val options = arrayOf("Editar nombre", "Borrar")
        AlertDialog.Builder(this)
            .setTitle(subcategory.name)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showEditSubcategoryDialog(masterPosition)
                    1 -> deleteSubcategory(masterPosition)
                }
            }
            .show()
    }

    private fun showEditSubcategoryDialog(masterPosition: Int) {
        val subcategory = masterSubcategories[masterPosition]
        val input = EditText(this).apply {
            setText(subcategory.name)
        }
        AlertDialog.Builder(this)
            .setTitle("Editar Subcategoría")
            .setView(input)
            .setPositiveButton("Guardar") { _, _ ->
                val newName = input.text.toString().ifEmpty { subcategory.name }
                masterSubcategories[masterPosition] = subcategory.copy(name = newName)
                saveCategories()
                filterSubcategories(etSearchSubcategory.text.toString())
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun deleteSubcategory(masterPosition: Int) {
        if (masterSubcategories.size <= 1) {
            Toast.makeText(this, "Debe existir al menos una subcategoría.", Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Borrar Subcategoría")
            .setMessage("¿Estás seguro de eliminar '${masterSubcategories[masterPosition].name}'?")
            .setPositiveButton("Sí") { _, _ ->
                masterSubcategories.removeAt(masterPosition)
                saveCategories()
                filterSubcategories(etSearchSubcategory.text.toString())
            }
            .setNegativeButton("No", null)
            .show()
    }
}

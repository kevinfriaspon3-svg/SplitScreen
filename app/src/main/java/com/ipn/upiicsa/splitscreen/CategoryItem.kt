package com.ipn.upiicsa.splitscreen

data class CategoryItem(
    val id: String,
    val name: String,
    val subcategories: List<SubcategoryItem>
)

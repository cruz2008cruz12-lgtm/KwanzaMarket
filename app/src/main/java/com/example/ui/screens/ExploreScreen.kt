package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ANGOLA_PROVINCES
import com.example.data.CategoryItem
import com.example.data.Product
import com.example.data.ProductCondition
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ProductGridCard
import com.example.ui.components.ProductGridSkeletonRows
import com.example.viewmodel.SortOption

@Composable
fun ExploreScreen(
    products: List<Product>,
    categories: List<CategoryItem>,
    favoriteIds: Set<String>,
    searchQuery: String,
    selectedCategory: String?,
    selectedProvince: String?,
    selectedCondition: ProductCondition?,
    sortOption: SortOption,
    columns: Int,
    isLoading: Boolean = false,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (String?) -> Unit,
    onSelectProvince: (String?) -> Unit,
    onSelectCondition: (ProductCondition?) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onClearFilters: () -> Unit,
    onProductClick: (Product) -> Unit,
    onToggleFavorite: (Product, Boolean) -> Unit
) {
    val hasActiveFilters = searchQuery.isNotBlank() ||
        selectedCategory != null ||
        selectedProvince != null ||
        selectedCondition != null ||
        sortOption != SortOption.RECENT

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Explorar Produtos",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (hasActiveFilters) {
                        TextButton(
                            onClick = onClearFilters,
                            modifier = Modifier.testTag("clear_filters_button")
                        ) {
                            Text("Limpar filtros", color = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("O que procura hoje?") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Limpar pesquisa")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explore_search_input")
                )
            }
        }

        // Categories strip
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("Todas") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
                items(categories, key = { it.slug }) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat.slug,
                        onClick = { onSelectCategory(if (selectedCategory == cat.slug) null else cat.slug) },
                        label = { Text(cat.name) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }
        }

        // Condition & Sort chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ProductCondition.entries) { cond ->
                    FilterChip(
                        selected = selectedCondition == cond,
                        onClick = { onSelectCondition(if (selectedCondition == cond) null else cond) },
                        label = { Text("Estado: ${cond.label}") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondary,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                        )
                    )
                }
                items(SortOption.entries) { opt ->
                    FilterChip(
                        selected = sortOption == opt,
                        onClick = { onSelectSort(opt) },
                        label = { Text(opt.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }
        }

        // Province chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedProvince == null,
                        onClick = { onSelectProvince(null) },
                        label = { Text("Todas províncias") }
                    )
                }
                items(ANGOLA_PROVINCES) { province ->
                    FilterChip(
                        selected = selectedProvince == province,
                        onClick = { onSelectProvince(if (selectedProvince == province) null else province) },
                        label = { Text(province) }
                    )
                }
            }
        }

        item {
            Text(
                text = if (isLoading && products.isEmpty()) "A carregar anúncios..."
                else "${products.size} resultado(s) encontrado(s)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        if (isLoading && products.isEmpty()) {
            item {
                ProductGridSkeletonRows(columns = columns, rowCount = 3)
            }
        } else if (products.isEmpty()) {
            item {
                EmptyStatePanel(
                    title = "Nenhum produto encontrado",
                    description = "Tente ajustar a pesquisa, categoria ou província selecionada.",
                    actionLabel = if (hasActiveFilters) "Limpar Filtros" else null,
                    onAction = if (hasActiveFilters) onClearFilters else null
                )
            }
        } else {
            val rows = products.chunked(columns.coerceAtLeast(2))
            items(rows) { rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowItems.forEach { product ->
                        ProductGridCard(
                            product = product,
                            isFavorite = product.id in favoriteIds,
                            onClick = { onProductClick(product) },
                            onToggleFavorite = { onToggleFavorite(product, product.id in favoriteIds) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat((columns.coerceAtLeast(2) - rowItems.size).coerceAtLeast(0)) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

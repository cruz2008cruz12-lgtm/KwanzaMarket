package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ANGOLA_PROVINCES
import com.example.data.CategoryItem
import com.example.data.Product
import com.example.data.PromotionType
import com.example.data.SellerProfile
import com.example.ui.components.BundledHeroImage
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HomeHeroAndCategoriesSkeleton
import com.example.ui.components.KwanzaWordmark
import com.example.ui.components.ProductGridCard
import com.example.ui.components.ProductGridSkeletonRows
import com.example.ui.components.SectionHeader
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.categoryIconFor
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.KwanzaGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ThemeMode
import com.google.firebase.Timestamp

@Composable
fun HomeScreen(
    products: List<Product>,
    sellers: List<SellerProfile>,
    categories: List<CategoryItem>,
    favoriteIds: Set<String>,
    cartCount: Int,
    unreadNotifCount: Int,
    selectedProvince: String?,
    themeMode: ThemeMode,
    columns: Int,
    isLoading: Boolean = false,
    onToggleTheme: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenCart: () -> Unit,
    onOpenNotifications: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectProvince: (String?) -> Unit,
    onProductClick: (Product) -> Unit,
    onToggleFavorite: (Product, Boolean) -> Unit,
    onOpenSellerHub: () -> Unit,
    onExploreAll: () -> Unit
) {
    val activeProducts = products.filter { it.status == "ATIVO" }
    val provinceFiltered = if (selectedProvince == null) activeProducts
    else activeProducts.filter { it.province.equals(selectedProvince, ignoreCase = true) }

    val featuredProducts = activeProducts.filter {
        it.featured || it.promotionType == PromotionType.DESTAQUE.name || it.promotionType == PromotionType.PREMIUM.name
    }
    val offerProducts = activeProducts.filter {
        it.promotionType == PromotionType.OFERTA.name || (it.compareAtPriceKz > it.priceKz && it.compareAtPriceKz > 0)
    }
    val bestSellers = activeProducts.sortedByDescending { it.salesCount }.take(8)
    val recentProducts = activeProducts.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
    val recommendedSellers = sellers.sortedWith(
        compareByDescending<SellerProfile> { it.verified }.thenByDescending { it.ratingAvg }
    ).take(10)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Top Brand Bar
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(top = 12.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    KwanzaWordmark()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("home_theme_toggle")
                        ) {
                            Icon(
                                imageVector = if (themeMode == ThemeMode.DARK) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = "Alternar modo claro/escuro",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("home_notifications_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadNotifCount > 0) {
                                        Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                            Text(
                                                unreadNotifCount.coerceAtMost(99).toString(),
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = "Notificações",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenCart,
                            modifier = Modifier.testTag("home_cart_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (cartCount > 0) {
                                        Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                            Text(
                                                cartCount.coerceAtMost(99).toString(),
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ShoppingCart,
                                    contentDescription = "Carrinho de compras",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Smart Search Bar trigger
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(50.dp)
                        .testTag("home_search_bar")
                        .clickable(onClick = onOpenSearch),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Pesquisar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Pesquisar telemóveis, moda, carros em Angola...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (isLoading && products.isEmpty()) {
            item {
                HomeHeroAndCategoriesSkeleton()
            }
            item {
                ProductGridSkeletonRows(columns = columns, rowCount = 2)
            }
        } else {
            // Hero Banner
            item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onExploreAll)
            ) {
                BundledHeroImage(
                    resId = R.drawable.img_hero_marketplace,
                    contentDescription = "Destaques KwanzaMarket Angola",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    ObsidianBlack.copy(alpha = 0.88f),
                                    ObsidianBlack.copy(alpha = 0.35f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(20.dp)
                        .fillMaxWidth(0.72f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = KwanzaGold
                    ) {
                        Text(
                            text = "MERCADO ANGOLANO",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianBlack,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Text(
                        text = "Compre e venda com segurança em Kz",
                        style = MaterialTheme.typography.headlineSmall,
                        color = CrispWhite
                    )
                    Button(
                        onClick = onOpenSellerHub,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KwanzaGold,
                            contentColor = ObsidianBlack
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("hero_publish_button")
                    ) {
                        Text("Publicar Anúncio", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // 12 Categories Horizontal Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "Categorias",
                    subtitle = "${categories.size} departamentos",
                    actionLabel = "Ver todas",
                    onAction = onExploreAll
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(categories, key = { it.slug }) { cat ->
                        Column(
                            modifier = Modifier
                                .width(78.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectCategory(cat.slug) }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = categoryIconFor(cat.iconKey),
                                        contentDescription = cat.name,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Special Offers Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(142.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onExploreAll)
            ) {
                BundledHeroImage(
                    resId = R.drawable.img_promo_offers,
                    contentDescription = "Ofertas especiais da semana",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(ObsidianBlack.copy(alpha = 0.88f), Color.Transparent)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(18.dp)
                        .fillMaxWidth(0.58f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "OFERTAS ESPECIAIS",
                        style = MaterialTheme.typography.labelSmall,
                        color = KwanzaGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Oportunidades diretas de vendedores locais",
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispWhite
                    )
                    Text(
                        text = "${offerProducts.size} oferta(s) ativa(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = CrispWhite.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Featured Products (Horizontal Rail)
        if (featuredProducts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Produtos em Destaque",
                        subtitle = "Seleção premium da página inicial",
                        actionLabel = "Explorar",
                        onAction = onExploreAll
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(featuredProducts, key = { "feat_${it.id}" }) { product ->
                            ProductGridCard(
                                product = product,
                                isFavorite = product.id in favoriteIds,
                                onClick = { onProductClick(product) },
                                onToggleFavorite = { onToggleFavorite(product, product.id in favoriteIds) },
                                modifier = Modifier.width(172.dp)
                            )
                        }
                    }
                }
            }
        }

        // Recommended Sellers
        if (recommendedSellers.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Vendedores Recomendados",
                        subtitle = "Lojas verificadas em Angola"
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recommendedSellers, key = { it.id }) { seller ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.width(190.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Storefront,
                                            contentDescription = seller.storeName,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = seller.storeName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (seller.verified) VerifiedBadge()
                                        }
                                        Text(
                                            text = seller.province,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                text = if (seller.ratingCount > 0) "${String.format("%.1f", seller.ratingAvg)} (${seller.ratingCount})"
                                                else "Novo vendedor",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Best Sellers Row (only when real sales exist)
        val withSales = bestSellers.filter { it.salesCount > 0 }
        if (withSales.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "Mais Vendidos",
                        subtitle = "Com base em encomendas concluídas"
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(withSales, key = { "best_${it.id}" }) { product ->
                            ProductGridCard(
                                product = product,
                                isFavorite = product.id in favoriteIds,
                                onClick = { onProductClick(product) },
                                onToggleFavorite = { onToggleFavorite(product, product.id in favoriteIds) },
                                modifier = Modifier.width(172.dp)
                            )
                        }
                    }
                }
            }
        }

        // Location Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Produtos por Localização",
                    subtitle = selectedProvince ?: "Todas as 18 províncias"
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedProvince == null,
                            onClick = { onSelectProvince(null) },
                            label = { Text("Toda Angola") },
                            leadingIcon = {
                                Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                    items(ANGOLA_PROVINCES) { province ->
                        FilterChip(
                            selected = selectedProvince == province,
                            onClick = { onSelectProvince(if (selectedProvince == province) null else province) },
                            label = { Text(province) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }
        }

        // Recently Published Responsive Product Grid
        item {
            SectionHeader(
                title = "Recentemente Publicados",
                subtitle = if (selectedProvince == null) "${recentProducts.size} anúncio(s) ativo(s)"
                else "${provinceFiltered.size} anúncio(s) em $selectedProvince",
                actionLabel = "Ver tudo",
                onAction = onExploreAll
            )
        }

        val gridSource = if (selectedProvince == null) recentProducts else provinceFiltered
        if (gridSource.isEmpty()) {
            item {
                EmptyStatePanel(
                    title = "Ainda não há anúncios publicados",
                    description = "Seja o primeiro vendedor nesta província. Publique o seu produto real em poucos segundos com fotografias e preço em Kz.",
                    actionLabel = "Publicar Primeiro Produto",
                    onAction = onOpenSellerHub
                )
            }
        } else {
            val rows = gridSource.chunked(columns.coerceAtLeast(2))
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
}

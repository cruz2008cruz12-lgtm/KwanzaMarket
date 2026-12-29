package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ANGOLA_PROVINCES
import com.example.data.CategoryItem
import com.example.data.ImageEncodingHelper
import com.example.data.MonetizationConfig
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.Product
import com.example.data.ProductCondition
import com.example.data.PromotionType
import com.example.data.SellerProfile
import com.example.data.UserProfile
import com.example.data.formatDateOnly
import com.example.data.formatKz
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SmartProductImage
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBgLight
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBgLight
import kotlinx.coroutines.launch

@Composable
fun SellerHubScreen(
    currentUserId: String,
    userProfile: UserProfile?,
    sellerProfile: SellerProfile?,
    myProducts: List<Product>,
    sellerOrders: List<Order>,
    categories: List<CategoryItem>,
    monetization: MonetizationConfig,
    isBusy: Boolean,
    onActivateSeller: (String, String, String, String) -> Unit,
    onSaveProduct: (
        existingId: String?,
        sellerName: String,
        title: String,
        description: String,
        priceKz: Long,
        compareAtPriceKz: Long,
        categoryId: String,
        condition: ProductCondition,
        province: String,
        municipality: String,
        stockQuantity: Long,
        imageUrls: List<String>,
        promotionType: PromotionType,
        status: String,
        onDone: () -> Unit
    ) -> Unit,
    onToggleProductStatus: (Product) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onUpdateOrderStatus: (String, OrderStatus) -> Unit
) {
    if (sellerProfile == null) {
        SellerOnboardingPanel(
            initialProvince = userProfile?.province ?: "Luanda",
            initialName = userProfile?.displayName?.takeIf { it.isNotBlank() }?.let { "Loja de $it" } ?: "",
            isBusy = isBusy,
            onActivate = onActivateSeller
        )
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }

    val tabs = listOf("Publicar", "Meus Anúncios (${myProducts.size})", "Vendas (${sellerOrders.size})", "Estatísticas")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(sellerProfile.storeName, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${sellerProfile.province} · Plano ${sellerProfile.plan}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 12.dp,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    tabs.forEachIndexed { idx, title ->
                        Tab(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            text = { Text(title, maxLines = 1) }
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> PublishProductForm(
                editing = editingProduct,
                sellerProfile = sellerProfile,
                categories = categories,
                isBusy = isBusy,
                onCancelEdit = { editingProduct = null },
                onSubmit = { title, desc, price, comparePrice, catId, cond, prov, mun, stock, imgs, promo ->
                    onSaveProduct(
                        editingProduct?.id,
                        sellerProfile.storeName,
                        title,
                        desc,
                        price,
                        comparePrice,
                        catId,
                        cond,
                        prov,
                        mun,
                        stock,
                        imgs,
                        promo,
                        editingProduct?.status ?: "ATIVO"
                    ) {
                        editingProduct = null
                        selectedTab = 1
                    }
                }
            )
            1 -> SellerListingsTab(
                products = myProducts,
                onEdit = { prod ->
                    editingProduct = prod
                    selectedTab = 0
                },
                onToggleStatus = onToggleProductStatus,
                onDelete = onDeleteProduct,
                onNewListing = {
                    editingProduct = null
                    selectedTab = 0
                }
            )
            2 -> SellerOrdersTab(
                orders = sellerOrders,
                onUpdateOrderStatus = onUpdateOrderStatus
            )
            3 -> SellerStatsTab(
                products = myProducts,
                orders = sellerOrders,
                monetization = monetization,
                sellerProfile = sellerProfile
            )
        }
    }
}

@Composable
private fun SellerOnboardingPanel(
    initialProvince: String,
    initialName: String,
    isBusy: Boolean,
    onActivate: (String, String, String, String) -> Unit
) {
    var storeName by remember { mutableStateOf(initialName) }
    var province by remember { mutableStateOf(initialProvince) }
    var municipality by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Filled.Storefront,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        "Abra a sua Loja no KwanzaMarket",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSecondary
                    )
                    Text(
                        "Publique produtos com várias fotografias, defina preços em Kwanzas (Kz), receba encomendas e fale diretamente com compradores em toda Angola.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.8f)
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Dados da Loja", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = storeName,
                        onValueChange = { storeName = it },
                        label = { Text("Nome da loja ou vendedor *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("seller_store_name_input")
                    )
                    Text("Província", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ANGOLA_PROVINCES) { prov ->
                            FilterChip(
                                selected = province == prov,
                                onClick = { province = prov },
                                label = { Text(prov) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = municipality,
                        onValueChange = { municipality = it },
                        label = { Text("Município / Bairro") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text("Descrição da sua loja") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onActivate(storeName, province, municipality, bio) },
                        enabled = !isBusy && storeName.trim().length >= 2,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("activate_seller_button")
                    ) {
                        Text(
                            if (isBusy) "A ativar loja..." else "Ativar Conta de Vendedor",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PublishProductForm(
    editing: Product?,
    sellerProfile: SellerProfile,
    categories: List<CategoryItem>,
    isBusy: Boolean,
    onCancelEdit: () -> Unit,
    onSubmit: (
        String, String, Long, Long, String, ProductCondition, String, String, Long, List<String>, PromotionType
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember(editing?.id) { mutableStateOf(editing?.title ?: "") }
    var description by remember(editing?.id) { mutableStateOf(editing?.description ?: "") }
    var priceText by remember(editing?.id) { mutableStateOf(editing?.priceKz?.takeIf { it > 0 }?.toString() ?: "") }
    var comparePriceText by remember(editing?.id) { mutableStateOf(editing?.compareAtPriceKz?.takeIf { it > 0 }?.toString() ?: "") }
    var categoryId by remember(editing?.id) { mutableStateOf(editing?.categoryId ?: categories.firstOrNull()?.slug ?: "outros") }
    var condition by remember(editing?.id) { mutableStateOf(ProductCondition.fromRaw(editing?.condition)) }
    var province by remember(editing?.id) { mutableStateOf(editing?.province ?: sellerProfile.province) }
    var municipality by remember(editing?.id) { mutableStateOf(editing?.municipality ?: sellerProfile.municipality) }
    var stockText by remember(editing?.id) { mutableStateOf((editing?.stockQuantity ?: 1L).toString()) }
    var promoType by remember(editing?.id) { mutableStateOf(PromotionType.fromRaw(editing?.promotionType)) }
    var encodingPhotos by remember { mutableStateOf(false) }
    var photoError by remember { mutableStateOf<String?>(null) }

    val images = remember(editing?.id) {
        mutableStateListOf<String>().apply { addAll(editing?.imageUrls.orEmpty()) }
    }

    // Zero-permission Android Photo Picker
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            encodingPhotos = true
            photoError = null
            scope.launch {
                val remaining = (4 - images.size).coerceAtLeast(0)
                uris.take(remaining).forEach { uri ->
                    ImageEncodingHelper.encodeUriToDataUrl(context, uri)
                        .onSuccess { encoded -> images.add(encoded) }
                        .onFailure { photoError = it.message ?: "Erro ao processar fotografia." }
                }
                encodingPhotos = false
            }
        }
    }

    val priceValue = priceText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val compareValue = comparePriceText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val stockValue = stockText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val isValid = title.trim().length >= 3 && description.trim().length >= 10 && priceValue > 0L

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (editing == null) "Publicar Novo Anúncio" else "Editar Anúncio",
                    style = MaterialTheme.typography.titleLarge
                )
                if (editing != null) {
                    OutlinedButton(onClick = onCancelEdit) { Text("Cancelar") }
                }
            }
        }

        // Photo Picker section
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Fotografias (${images.size}/4)", style = MaterialTheme.typography.titleSmall)
                        if (encodingPhotos) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (images.size < 4) {
                            item {
                                Surface(
                                    modifier = Modifier
                                        .size(86.dp)
                                        .testTag("pick_photos_button")
                                        .clickable {
                                            photoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = "Adicionar fotos")
                                        Text("Adicionar", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                        items(images.indices.toList()) { idx ->
                            Box(modifier = Modifier.size(86.dp)) {
                                SmartProductImage(
                                    imageSource = images[idx],
                                    contentDescription = "Foto ${idx + 1}",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                IconButton(
                                    onClick = { images.removeAt(idx) },
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.85f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Remover foto",
                                            tint = MaterialTheme.colorScheme.onSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (!photoError.isNullOrBlank()) {
                        Text(photoError!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Nome do produto *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("publish_title_input")
            )
        }

        item {
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Descrição detalhada (mín. 10 caracteres) *") },
                minLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("publish_description_input")
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { c -> c.isDigit() } },
                    label = { Text("Preço (Kz) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("publish_price_input")
                )
                OutlinedTextField(
                    value = comparePriceText,
                    onValueChange = { comparePriceText = it.filter { c -> c.isDigit() } },
                    label = { Text("Preço antigo (opcional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            OutlinedTextField(
                value = stockText,
                onValueChange = { stockText = it.filter { c -> c.isDigit() } },
                label = { Text("Quantidade disponível *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Text("Categoria", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories, key = { it.slug }) { cat ->
                    FilterChip(
                        selected = categoryId == cat.slug,
                        onClick = { categoryId = cat.slug },
                        label = { Text(cat.name) }
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Estado:", style = MaterialTheme.typography.labelMedium)
                ProductCondition.entries.forEach { cond ->
                    FilterChip(
                        selected = condition == cond,
                        onClick = { condition = cond },
                        label = { Text(cond.label) }
                    )
                }
            }
        }

        item {
            Text("Localização (Província)", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ANGOLA_PROVINCES) { prov ->
                    FilterChip(
                        selected = province == prov,
                        onClick = { province = prov },
                        label = { Text(prov) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = municipality,
                onValueChange = { municipality = it },
                label = { Text("Município / Bairro") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Text("Tipo de Promoção", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PromotionType.entries) { promo ->
                    FilterChip(
                        selected = promoType == promo,
                        onClick = { promoType = promo },
                        label = { Text(promo.label) }
                    )
                }
            }
        }

        item {
            Button(
                onClick = {
                    onSubmit(
                        title, description, priceValue, compareValue, categoryId,
                        condition, province, municipality, stockValue, images.toList(), promoType
                    )
                },
                enabled = isValid && !isBusy && !encodingPhotos,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("publish_submit_button")
            ) {
                Text(
                    if (isBusy) "A guardar..."
                    else if (editing == null) "Publicar Anúncio"
                    else "Guardar Alterações",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SellerListingsTab(
    products: List<Product>,
    onEdit: (Product) -> Unit,
    onToggleStatus: (Product) -> Unit,
    onDelete: (String) -> Unit,
    onNewListing: () -> Unit
) {
    if (products.isEmpty()) {
        EmptyStatePanel(
            title = "Sem anúncios publicados",
            description = "Comece a vender publicando o seu primeiro produto com fotografias e preço em Kwanzas.",
            actionLabel = "Publicar Produto",
            onAction = onNewListing,
            modifier = Modifier.fillMaxSize()
        )
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(products, key = { it.id }) { prod ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SmartProductImage(
                            imageSource = prod.imageUrls.firstOrNull(),
                            contentDescription = prod.title,
                            modifier = Modifier
                                .size(70.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(prod.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(formatKz(prod.priceKz), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    label = prod.status,
                                    backgroundColor = if (prod.status == "ATIVO") StatusSuccessBgLight else StatusWarningBgLight,
                                    contentColor = if (prod.status == "ATIVO") StatusSuccess else StatusWarning
                                )
                                Text("Stock: ${prod.stockQuantity}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row {
                            IconButton(onClick = { onEdit(prod) }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Editar anúncio")
                            }
                            IconButton(onClick = { onToggleStatus(prod) }) {
                                Icon(
                                    if (prod.status == "ATIVO") Icons.Filled.PauseCircle else Icons.Filled.PlayCircle,
                                    contentDescription = if (prod.status == "ATIVO") "Pausar" else "Ativar"
                                )
                            }
                            IconButton(onClick = { onDelete(prod.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Eliminar", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerOrdersTab(
    orders: List<Order>,
    onUpdateOrderStatus: (String, OrderStatus) -> Unit
) {
    if (orders.isEmpty()) {
        EmptyStatePanel(
            title = "Nenhuma encomenda recebida",
            description = "Assim que um comprador fizer uma encomenda dos seus produtos, ela aparecerá aqui.",
            modifier = Modifier.fillMaxSize()
        )
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(orders, key = { it.id }) { order ->
                val status = OrderStatus.fromRaw(order.orderStatus)
                val payStatus = PaymentStatus.fromRaw(order.paymentStatus)
                val payMethod = PaymentMethod.fromRaw(order.paymentMethod)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Comprador: ${order.buyerName}", style = MaterialTheme.typography.titleSmall)
                            Text(formatDateOnly(order.createdAt), style = MaterialTheme.typography.labelSmall)
                        }
                        Text("${payMethod.label} · Ref: ${order.paymentReference}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Pagamento: ${payStatus.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                        Text("Total: ${formatKz(order.totalKz)} (Comissão: ${formatKz(order.commissionKz)})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Entrega: ${order.deliveryAddress}, ${order.deliveryProvince} · ${order.deliveryPhone}", style = MaterialTheme.typography.bodySmall)
                        StatusPill(
                            label = status.label,
                            backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (status != OrderStatus.ENTREGUE && status != OrderStatus.CANCELADO) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (status == OrderStatus.AGUARDANDO_PAGAMENTO) {
                                    Button(onClick = { onUpdateOrderStatus(order.id, OrderStatus.CONFIRMADO) }) {
                                        Text("Confirmar")
                                    }
                                }
                                if (status == OrderStatus.CONFIRMADO) {
                                    Button(onClick = { onUpdateOrderStatus(order.id, OrderStatus.ENVIADO) }) {
                                        Text("Marcar Enviado")
                                    }
                                }
                                OutlinedButton(onClick = { onUpdateOrderStatus(order.id, OrderStatus.CANCELADO) }) {
                                    Text("Cancelar")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerStatsTab(
    products: List<Product>,
    orders: List<Order>,
    monetization: MonetizationConfig,
    sellerProfile: SellerProfile
) {
    val delivered = orders.filter { it.orderStatus == OrderStatus.ENTREGUE.name }
    val grossRevenue = delivered.sumOf { it.totalKz }
    val totalCommissions = delivered.sumOf { it.commissionKz }
    val netRevenue = grossRevenue - totalCommissions
    val activeCount = products.count { it.status == "ATIVO" }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricStatCard("Receita Líquida", formatKz(netRevenue), Modifier.weight(1f))
                MetricStatCard("Vendas Concluídas", delivered.size.toString(), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricStatCard("Anúncios Ativos", activeCount.toString(), Modifier.weight(1f))
                MetricStatCard("Comissões (${monetization.commissionRatePct}%)", formatKz(totalCommissions), Modifier.weight(1f))
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Planos e Monetização", style = MaterialTheme.typography.titleMedium)
                    Text("Plano atual: ${sellerProfile.plan}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text("• Comissão por venda concluída: ${monetization.commissionRatePct}%", style = MaterialTheme.typography.bodySmall)
                    Text("• Anúncio Premium: ${formatKz(monetization.premiumAdFeeKz)}", style = MaterialTheme.typography.bodySmall)
                    Text("• Destaque na página inicial: ${formatKz(monetization.featuredHomeFeeKz)}", style = MaterialTheme.typography.bodySmall)
                    Text("• Plano Vendedor Pro (mensal): ${formatKz(monetization.proSellerMonthlyFeeKz)}", style = MaterialTheme.typography.bodySmall)
                    Text("• Publicidade empresarial: ${formatKz(monetization.businessBannerFeeKz)}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
fun MetricStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

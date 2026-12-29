package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CategoryItem
import com.example.data.MonetizationConfig
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.PaymentStatus
import com.example.data.Product
import com.example.data.ReportItem
import com.example.data.ReportStatus
import com.example.data.SellerPlan
import com.example.data.SellerProfile
import com.example.data.UserProfile
import com.example.data.formatKz
import com.example.ui.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    users: List<UserProfile>,
    sellers: List<SellerProfile>,
    products: List<Product>,
    orders: List<Order>,
    reports: List<ReportItem>,
    categories: List<CategoryItem>,
    monetization: MonetizationConfig,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSaveMonetization: (MonetizationConfig) -> Unit,
    onToggleProductFeatured: (String, Boolean, String) -> Unit,
    onUpdateOrderPayment: (String, PaymentStatus, OrderStatus) -> Unit,
    onUpdateReport: (String, ReportStatus) -> Unit,
    onUpdateSeller: (String, Boolean, SellerPlan) -> Unit,
    onSaveCategory: (String, String, String, Long, Boolean) -> Unit
) {
    BackHandler(onBack = onBack)
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Visão Geral", "Monetização", "Anúncios", "Encomendas", "Denúncias", "Categorias", "Vendedores")

    val confirmedOrders = orders.filter {
        it.paymentStatus == PaymentStatus.CONFIRMADO_SERVIDOR.name || it.orderStatus == OrderStatus.ENTREGUE.name
    }
    val platformRevenueKz = confirmedOrders.sumOf { it.commissionKz }
    val buyersCount = users.count { !it.sellerEnabled }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Painel Administrativo") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            PrimaryScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label, maxLines = 1) }
                    )
                }
            }

            when (selectedTab) {
                0 -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MetricStatCard("Total Utilizadores", users.size.toString(), Modifier.weight(1f))
                            MetricStatCard("Vendedores", sellers.size.toString(), Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MetricStatCard("Compradores", buyersCount.toString(), Modifier.weight(1f))
                            MetricStatCard("Anúncios Publicados", products.size.toString(), Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MetricStatCard("Vendas Confirmadas", confirmedOrders.size.toString(), Modifier.weight(1f))
                            MetricStatCard("Receita Plataforma", formatKz(platformRevenueKz), Modifier.weight(1f))
                        }
                    }
                    item {
                        MetricStatCard(
                            "Denúncias Abertas",
                            reports.count { it.status == ReportStatus.ABERTA.name }.toString(),
                            Modifier.fillMaxWidth()
                        )
                    }
                }

                1 -> AdminMonetizationTab(monetization, isBusy, onSaveMonetization)

                2 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(products, key = { it.id }) { prod ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(prod.title, style = MaterialTheme.typography.titleSmall)
                                Text("${prod.sellerName} · ${formatKz(prod.priceKz)} · ${prod.status}", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = prod.featured,
                                        onClick = { onToggleProductFeatured(prod.id, !prod.featured, prod.status) },
                                        label = { Text(if (prod.featured) "Em Destaque" else "Destacar") }
                                    )
                                    OutlinedButton(onClick = {
                                        val next = if (prod.status == "REMOVIDO") "ATIVO" else "REMOVIDO"
                                        onToggleProductFeatured(prod.id, prod.featured, next)
                                    }) {
                                        Text(if (prod.status == "REMOVIDO") "Restaurar" else "Remover")
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(orders, key = { it.id }) { order ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${order.buyerName} → ${order.sellerName}", style = MaterialTheme.typography.titleSmall)
                                Text("${formatKz(order.totalKz)} · Comissão: ${formatKz(order.commissionKz)} · Ref: ${order.paymentReference}", style = MaterialTheme.typography.bodySmall)
                                StatusPill(
                                    label = "${PaymentStatus.fromRaw(order.paymentStatus).label} · ${OrderStatus.fromRaw(order.orderStatus).label}",
                                    backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        onUpdateOrderPayment(order.id, PaymentStatus.CONFIRMADO_SERVIDOR, OrderStatus.CONFIRMADO)
                                    }) { Text("Confirmar Servidor") }
                                    OutlinedButton(onClick = {
                                        onUpdateOrderPayment(order.id, PaymentStatus.REJEITADO, OrderStatus.CANCELADO)
                                    }) { Text("Rejeitar") }
                                }
                            }
                        }
                    }
                }

                4 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (reports.isEmpty()) {
                        item { Text("Sem denúncias registadas.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    items(reports, key = { it.id }) { rep ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${rep.targetType}: ${rep.targetTitle}", style = MaterialTheme.typography.titleSmall)
                                Text("Motivo: ${rep.reason}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                if (rep.details.isNotBlank()) Text(rep.details, style = MaterialTheme.typography.bodySmall)
                                Text("Estado: ${ReportStatus.fromRaw(rep.status).label}", style = MaterialTheme.typography.labelSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { onUpdateReport(rep.id, ReportStatus.EM_ANALISE) }) { Text("Analisar") }
                                    Button(onClick = { onUpdateReport(rep.id, ReportStatus.RESOLVIDA) }) { Text("Resolver") }
                                    OutlinedButton(onClick = { onUpdateReport(rep.id, ReportStatus.DESCARTADA) }) { Text("Descartar") }
                                }
                            }
                        }
                    }
                }

                5 -> AdminCategoriesTab(categories, onSaveCategory)

                6 -> LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(sellers, key = { it.id }) { seller ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text(seller.storeName, style = MaterialTheme.typography.titleSmall)
                                        Text("${seller.province} · Plano: ${seller.plan}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Verificada", style = MaterialTheme.typography.labelSmall)
                                        Switch(
                                            checked = seller.verified,
                                            onCheckedChange = { checked ->
                                                onUpdateSeller(seller.id, checked, SellerPlan.fromRaw(seller.plan))
                                            }
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SellerPlan.entries.forEach { plan ->
                                        FilterChip(
                                            selected = seller.plan == plan.name,
                                            onClick = { onUpdateSeller(seller.id, seller.verified, plan) },
                                            label = { Text(plan.label) }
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
}

@Composable
private fun AdminMonetizationTab(
    config: MonetizationConfig,
    isBusy: Boolean,
    onSave: (MonetizationConfig) -> Unit
) {
    var commission by remember(config.commissionRatePct) { mutableStateOf(config.commissionRatePct.toString()) }
    var premiumAd by remember(config.premiumAdFeeKz) { mutableStateOf(config.premiumAdFeeKz.toString()) }
    var featuredHome by remember(config.featuredHomeFeeKz) { mutableStateOf(config.featuredHomeFeeKz.toString()) }
    var proPlan by remember(config.proSellerMonthlyFeeKz) { mutableStateOf(config.proSellerMonthlyFeeKz.toString()) }
    var bannerFee by remember(config.businessBannerFeeKz) { mutableStateOf(config.businessBannerFeeKz.toString()) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Configuração de Comissões, Preços e Planos", style = MaterialTheme.typography.titleMedium)
        }
        item {
            OutlinedTextField(
                value = commission,
                onValueChange = { commission = it },
                label = { Text("Comissão sobre vendas (%)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("admin_commission_input")
            )
        }
        item {
            OutlinedTextField(
                value = premiumAd,
                onValueChange = { premiumAd = it.filter(Char::isDigit) },
                label = { Text("Publicação de anúncio premium (Kz)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = featuredHome,
                onValueChange = { featuredHome = it.filter(Char::isDigit) },
                label = { Text("Produto destacado na página inicial (Kz)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = proPlan,
                onValueChange = { proPlan = it.filter(Char::isDigit) },
                label = { Text("Plano mensal vendedor Pro (Kz)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = bannerFee,
                onValueChange = { bannerFee = it.filter(Char::isDigit) },
                label = { Text("Publicidade de empresas (Kz)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Button(
                onClick = {
                    onSave(
                        MonetizationConfig(
                            commissionRatePct = commission.replace(',', '.').toDoubleOrNull() ?: 5.0,
                            premiumAdFeeKz = premiumAd.toLongOrNull() ?: 0L,
                            featuredHomeFeeKz = featuredHome.toLongOrNull() ?: 0L,
                            proSellerMonthlyFeeKz = proPlan.toLongOrNull() ?: 0L,
                            businessBannerFeeKz = bannerFee.toLongOrNull() ?: 0L
                        )
                    )
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("admin_save_monetization_button")
            ) {
                Text("Guardar Configurações")
            }
        }
    }
}

@Composable
private fun AdminCategoriesTab(
    categories: List<CategoryItem>,
    onSaveCategory: (String, String, String, Long, Boolean) -> Unit
) {
    var slug by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Adicionar Categoria", style = MaterialTheme.typography.titleSmall)
                    OutlinedTextField(value = slug, onValueChange = { slug = it }, label = { Text("Identificador (ex: livros)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome exibido") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            onSaveCategory(slug, name, "category", (categories.size + 1).toLong(), true)
                            slug = ""
                            name = ""
                        },
                        enabled = slug.trim().length >= 2 && name.trim().length >= 2
                    ) { Text("Guardar Categoria") }
                }
            }
        }
        items(categories, key = { it.slug }) { cat ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(cat.name, style = MaterialTheme.typography.titleSmall)
                        Text(cat.slug, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = cat.active,
                        onCheckedChange = { active -> onSaveCategory(cat.slug, cat.name, cat.iconKey, cat.sortOrder, active) }
                    )
                }
            }
        }
    }
}

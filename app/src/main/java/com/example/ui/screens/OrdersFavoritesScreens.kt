package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppNotification
import com.example.data.FavoriteItem
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.Product
import com.example.data.formatDateOnly
import com.example.data.formatKz
import com.example.data.formatTimestamp
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ListCardSkeleton
import com.example.ui.components.ProductGridCard
import com.example.ui.components.ProductGridSkeletonRows
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBgLight
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBgLight
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBgLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(
    orders: List<Order>,
    isLoading: Boolean = false,
    onBack: () -> Unit,
    onUpdateOrderStatus: (String, OrderStatus) -> Unit,
    onSubmitReview: (Order, Long, String) -> Unit
) {
    BackHandler(onBack = onBack)
    var reviewTarget by remember { mutableStateOf<Order?>(null) }
    var rating by remember { mutableLongStateOf(5L) }
    var comment by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Minhas Encomendas") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("orders_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        if (isLoading && orders.isEmpty()) {
            ListCardSkeleton(
                itemCount = 4,
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            )
        } else if (orders.isEmpty()) {
            EmptyStatePanel(
                title = "Ainda sem encomendas",
                description = "O histórico das suas compras e estado de confirmação aparecerão aqui.",
                actionLabel = "Voltar",
                onAction = onBack,
                modifier = Modifier.padding(innerPadding).fillMaxSize()
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(orders, key = { it.id }) { order ->
                    val status = OrderStatus.fromRaw(order.orderStatus)
                    val payStatus = PaymentStatus.fromRaw(order.paymentStatus)
                    val payMethod = PaymentMethod.fromRaw(order.paymentMethod)
                    val (pillBg, pillFg) = when (status) {
                        OrderStatus.ENTREGUE -> StatusSuccessBgLight to StatusSuccess
                        OrderStatus.CANCELADO -> StatusDangerBgLight to StatusDanger
                        else -> StatusWarningBgLight to StatusWarning
                    }

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Loja: ${order.sellerName}", style = MaterialTheme.typography.titleSmall)
                                Text(formatDateOnly(order.createdAt), style = MaterialTheme.typography.labelSmall)
                            }
                            order.parsedItems().forEach { line ->
                                Text(
                                    "${line.quantity}x ${line.title} — ${formatKz(line.priceKz * line.quantity)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(
                                "Total: ${formatKz(order.totalKz)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${payMethod.label} · Ref: ${order.paymentReference}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Pagamento: ${payStatus.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(label = status.label, backgroundColor = pillBg, contentColor = pillFg)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (status == OrderStatus.AGUARDANDO_PAGAMENTO) {
                                        OutlinedButton(onClick = { onUpdateOrderStatus(order.id, OrderStatus.CANCELADO) }) {
                                            Text("Cancelar")
                                        }
                                    }
                                    if (status == OrderStatus.ENVIADO) {
                                        Button(onClick = { onUpdateOrderStatus(order.id, OrderStatus.ENTREGUE) }) {
                                            Text("Recebi")
                                        }
                                    }
                                    if (status == OrderStatus.ENTREGUE || status == OrderStatus.CONFIRMADO) {
                                        TextButton(onClick = {
                                            reviewTarget = order
                                            rating = 5L
                                            comment = ""
                                        }) {
                                            Text("Avaliar")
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

    reviewTarget?.let { order ->
        AlertDialog(
            onDismissRequest = { reviewTarget = null },
            title = { Text("Avaliar ${order.sellerName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (1L..5L).forEach { star ->
                            IconButton(onClick = { rating = star }) {
                                Icon(
                                    imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = "$star estrelas",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        label = { Text("Comentário (mín. 3 caracteres)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitReview(order, rating, comment)
                        reviewTarget = null
                    },
                    enabled = comment.trim().length >= 3
                ) { Text("Enviar Avaliação") }
            },
            dismissButton = {
                TextButton(onClick = { reviewTarget = null }) { Text("Cancelar") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    favorites: List<FavoriteItem>,
    allProducts: List<Product>,
    isLoading: Boolean = false,
    onBack: () -> Unit,
    onProductClick: (Product) -> Unit,
    onToggleFavorite: (Product, Boolean) -> Unit
) {
    BackHandler(onBack = onBack)
    val favIds = favorites.map { it.productId }.toSet()
    val favProducts = allProducts.filter { it.id in favIds }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Favoritos (${favorites.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        if (isLoading && favProducts.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(top = 16.dp)
            ) {
                ProductGridSkeletonRows(columns = 2, rowCount = 2)
            }
        } else if (favProducts.isEmpty()) {
            EmptyStatePanel(
                title = "Nenhum favorito guardado",
                description = "Toque no coração em qualquer anúncio para guardar aqui e acompanhar facilmente.",
                actionLabel = "Voltar",
                onAction = onBack,
                modifier = Modifier.padding(innerPadding).fillMaxSize()
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(favProducts.chunked(2)) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { prod ->
                            ProductGridCard(
                                product = prod,
                                isFavorite = true,
                                onClick = { onProductClick(prod) },
                                onToggleFavorite = { onToggleFavorite(prod, true) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notifications: List<AppNotification>,
    isLoading: Boolean = false,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notificações") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        if (isLoading && notifications.isEmpty()) {
            ListCardSkeleton(
                itemCount = 5,
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            )
        } else if (notifications.isEmpty()) {
            EmptyStatePanel(
                title = "Sem notificações",
                description = "Atualizações sobre encomendas e mensagens aparecerão aqui.",
                modifier = Modifier.padding(innerPadding).fillMaxSize()
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notifications, key = { it.id }) { notif ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (!notif.read) onMarkRead(notif.id) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (notif.read) MaterialTheme.colorScheme.surface
                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Filled.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(notif.title, style = MaterialTheme.typography.titleSmall)
                                Text(notif.body, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    formatTimestamp(notif.createdAt),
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

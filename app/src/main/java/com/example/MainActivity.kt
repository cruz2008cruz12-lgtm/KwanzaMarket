package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.MarketplaceRepository
import com.example.data.MonetizationConfig
import com.example.data.OrderStatus
import com.example.data.ThemePreferences
import com.example.data.authStateFlow
import com.example.data.signOutUser
import com.example.ui.components.BusyActionOverlay
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CartCheckoutScreen
import com.example.ui.screens.ChatListScreen
import com.example.ui.screens.ChatRoomScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SellerHubScreen
import com.example.ui.theme.KwanzaMarketTheme
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.MarketplaceViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("Início", Icons.Filled.Home, Icons.Outlined.Home),
    EXPLORE("Explorar", Icons.Filled.Explore, Icons.Outlined.Explore),
    SELL("Vender", Icons.Filled.AddBusiness, Icons.Outlined.AddBusiness),
    CHAT("Chat", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    PROFILE("Perfil", Icons.Filled.Person, Icons.Outlined.Person)
}

private sealed interface SubScreen {
    data object None : SubScreen
    data class ProductDetail(val productId: String) : SubScreen
    data object CartCheckout : SubScreen
    data object Orders : SubScreen
    data object Favorites : SubScreen
    data object Notifications : SubScreen
    data class ChatRoom(val conversationId: String) : SubScreen
    data object AdminDashboard : SubScreen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefs = remember(context) { ThemePreferences(context) }
            val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val scope = rememberCoroutineScope()

            KwanzaMarketTheme(themeMode = themeMode) {
                AppContent(
                    themeMode = themeMode,
                    onSetThemeMode = { mode -> scope.launch { prefs.setThemeMode(mode) } }
                )
            }
        }
    }
}

@Composable
private fun AppContent(
    themeMode: ThemeMode,
    onSetThemeMode: (ThemeMode) -> Unit,
    auth: FirebaseAuth = Firebase.auth
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedMarketplaceApp(
                user = user,
                themeMode = themeMode,
                onSetThemeMode = onSetThemeMode
            )
        }
    }
}

@Composable
private fun AuthenticatedMarketplaceApp(
    user: FirebaseUser,
    themeMode: ThemeMode,
    onSetThemeMode: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: MarketplaceViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                MarketplaceViewModel(
                    repository = MarketplaceRepository(db),
                    currentUserId = user.uid,
                    initialDisplayName = user.displayName ?: "",
                    initialEmail = user.email ?: "",
                    initialEmailVerified = user.isEmailVerified,
                    initialPhotoUrl = user.photoUrl?.toString() ?: ""
                )
            }
        }
    )

    LaunchedEffect(viewModel) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var subScreen by remember { mutableStateOf<SubScreen>(SubScreen.None) }

    val userProfileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val sellersState by viewModel.sellers.collectAsStateWithLifecycle()
    val productsState by viewModel.products.collectAsStateWithLifecycle()
    val filteredProducts by viewModel.filteredProducts.collectAsStateWithLifecycle()
    val favoritesState by viewModel.favorites.collectAsStateWithLifecycle()
    val cartState by viewModel.cart.collectAsStateWithLifecycle()
    val myOrdersState by viewModel.myOrders.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversations.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notifications.collectAsStateWithLifecycle()
    val reviewsState by viewModel.reviews.collectAsStateWithLifecycle()
    val monetizationState by viewModel.monetizationConfig.collectAsStateWithLifecycle()
    val categories by viewModel.activeCategories.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedProvince by viewModel.selectedProvince.collectAsStateWithLifecycle()
    val selectedCondition by viewModel.selectedCondition.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()

    val userProfile = (userProfileState as? UiState.Success)?.data
    val sellers = (sellersState as? UiState.Success)?.data.orEmpty()
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val favorites = (favoritesState as? UiState.Success)?.data.orEmpty()
    val favoriteIds = favorites.map { it.productId }.toSet()
    val cartItems = (cartState as? UiState.Success)?.data.orEmpty()
    val myOrders = (myOrdersState as? UiState.Success)?.data.orEmpty()
    val buyerOrders = myOrders.filter { it.buyerId == user.uid }
    val sellerOrders = myOrders.filter { it.sellerId == user.uid }
    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val reviews = (reviewsState as? UiState.Success)?.data.orEmpty()
    val monetization = (monetizationState as? UiState.Success)?.data ?: MonetizationConfig()
    val mySellerProfile = sellers.firstOrNull { it.ownerId == user.uid }
    val myProducts = products.filter { it.sellerId == user.uid }

    val displayName = userProfile?.displayName?.ifBlank { user.displayName ?: "Utilizador" } ?: (user.displayName ?: "Utilizador")
    val cartTotalItems = cartItems.sumOf { it.quantity }.toInt()
    val unreadNotifCount = notifications.count { !it.read }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 600.dp
            val gridColumns = when {
                maxWidth >= 960.dp -> 4
                maxWidth >= 600.dp -> 3
                else -> 2
            }

            // Secondary full-screen destinations
            when (val screen = subScreen) {
                is SubScreen.ProductDetail -> {
                    val prod = products.firstOrNull { it.id == screen.productId }
                    if (prod != null) {
                        ProductDetailScreen(
                            product = prod,
                            seller = sellers.firstOrNull { it.ownerId == prod.sellerId },
                            reviews = reviews,
                            isFavorite = prod.id in favoriteIds,
                            isOwnProduct = prod.sellerId == user.uid,
                            onBack = { subScreen = SubScreen.None },
                            onToggleFavorite = { viewModel.toggleFavorite(prod, prod.id in favoriteIds) },
                            onAddToCart = { viewModel.addToCart(prod) },
                            onBuyNow = {
                                viewModel.addToCart(prod)
                                subScreen = SubScreen.CartCheckout
                            },
                            onMessageSeller = {
                                viewModel.startConversation(displayName, prod) { convId ->
                                    subScreen = SubScreen.ChatRoom(convId)
                                }
                            },
                            onReportListing = { reason, details ->
                                viewModel.submitReport(displayName, "PRODUTO", prod.id, prod.title, reason, details)
                            }
                        )
                    } else {
                        subScreen = SubScreen.None
                    }
                }

            SubScreen.CartCheckout -> {
                CartCheckoutScreen(
                    cartItems = cartItems,
                    userProfile = userProfile,
                    monetization = monetization,
                    isBusy = isBusy,
                    onBack = { subScreen = SubScreen.None },
                    onUpdateQuantity = { item, qty -> viewModel.updateCartQuantity(item, qty) },
                    onPlaceOrder = { method, prov, addr, phone, notes ->
                        viewModel.placeOrder(
                            buyerName = displayName,
                            cartItems = cartItems,
                            paymentMethod = method,
                            deliveryProvince = prov,
                            deliveryAddress = addr,
                            deliveryPhone = phone,
                            notes = notes,
                            commissionRatePct = monetization.commissionRatePct
                        ) { subScreen = SubScreen.Orders }
                    }
                )
            }

            SubScreen.Orders -> {
                OrdersScreen(
                    orders = buyerOrders,
                    isLoading = myOrdersState is UiState.Loading,
                    onBack = { subScreen = SubScreen.None },
                    onUpdateOrderStatus = { id, status -> viewModel.updateOrderStatus(id, status) },
                    onSubmitReview = { order, rating, comment ->
                        val firstProd = order.parsedItems().firstOrNull()?.productId.orEmpty()
                        viewModel.submitReview(displayName, order.sellerId, firstProd, order.id, rating, comment)
                    }
                )
            }

            SubScreen.Favorites -> {
                FavoritesScreen(
                    favorites = favorites,
                    allProducts = products,
                    isLoading = favoritesState is UiState.Loading || productsState is UiState.Loading,
                    onBack = { subScreen = SubScreen.None },
                    onProductClick = { subScreen = SubScreen.ProductDetail(it.id) },
                    onToggleFavorite = { prod, fav -> viewModel.toggleFavorite(prod, fav) }
                )
            }

            SubScreen.Notifications -> {
                NotificationsScreen(
                    notifications = notifications,
                    isLoading = notificationsState is UiState.Loading,
                    onBack = { subScreen = SubScreen.None },
                    onMarkRead = { viewModel.markNotificationRead(it) }
                )
            }

            is SubScreen.ChatRoom -> {
                val conv = conversations.firstOrNull { it.id == screen.conversationId }
                if (conv != null) {
                    val chatVm: ChatViewModel = viewModel(
                        key = "${user.uid}_${conv.id}",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                ChatViewModel(MarketplaceRepository(db), user.uid, conv.id)
                            }
                        }
                    )
                    val messagesState by chatVm.messages.collectAsStateWithLifecycle()
                    val isSending by chatVm.isSending.collectAsStateWithLifecycle()
                    val chatErr by chatVm.errorMessage.collectAsStateWithLifecycle()

                    ChatRoomScreen(
                        conversation = conv,
                        currentUserId = user.uid,
                        messagesState = messagesState,
                        isSending = isSending,
                        errorMessage = chatErr,
                        onBack = { subScreen = SubScreen.None },
                        onSendMessage = { text -> chatVm.sendMessage(conv, displayName, text) },
                        onOpenProduct = { prodId -> subScreen = SubScreen.ProductDetail(prodId) }
                    )
                } else {
                    subScreen = SubScreen.None
                }
            }

            SubScreen.AdminDashboard -> {
                if (isAdmin) {
                    LaunchedEffect(isAdmin) { viewModel.startAdminStreamsIfAuthorized() }
                    val adminUsersState by viewModel.adminUsers.collectAsStateWithLifecycle()
                    val adminOrdersState by viewModel.adminOrders.collectAsStateWithLifecycle()
                    val adminReportsState by viewModel.adminReports.collectAsStateWithLifecycle()

                    AdminDashboardScreen(
                        users = (adminUsersState as? UiState.Success)?.data.orEmpty(),
                        sellers = sellers,
                        products = products,
                        orders = (adminOrdersState as? UiState.Success)?.data.orEmpty(),
                        reports = (adminReportsState as? UiState.Success)?.data.orEmpty(),
                        categories = categories,
                        monetization = monetization,
                        isBusy = isBusy,
                        onBack = { subScreen = SubScreen.None },
                        onSaveMonetization = { viewModel.adminSaveMonetization(it) },
                        onToggleProductFeatured = { id, feat, st -> viewModel.adminToggleFeatured(id, feat, st) },
                        onUpdateOrderPayment = { id, ps, os -> viewModel.adminUpdateOrderPayment(id, ps, os) },
                        onUpdateReport = { id, st -> viewModel.adminUpdateReport(id, st) },
                        onUpdateSeller = { id, ver, plan -> viewModel.adminUpdateSeller(id, ver, plan) },
                        onSaveCategory = { slug, name, icon, order, active -> viewModel.adminSaveCategory(slug, name, icon, order, active) }
                    )
                } else {
                    subScreen = SubScreen.None
                }
            }

            SubScreen.None -> {
                // Primary Adaptive Scaffold (Bottom NavigationBar on Compact, NavigationRail on Medium/Expanded)
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!isExpanded) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = {
                        (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.985f)) togetherWith
                            fadeOut(tween(140))
                    },
                    label = "mainTabTransition",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                when (tab) {
                    MainTab.HOME -> HomeScreen(
                        products = products,
                        sellers = sellers,
                        categories = categories,
                        favoriteIds = favoriteIds,
                        cartCount = cartTotalItems,
                        unreadNotifCount = unreadNotifCount,
                        selectedProvince = selectedProvince,
                        themeMode = themeMode,
                        columns = gridColumns,
                        isLoading = productsState is UiState.Loading,
                        onToggleTheme = {
                            onSetThemeMode(if (themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK)
                        },
                        onOpenSearch = { currentTab = MainTab.EXPLORE },
                        onOpenCart = { subScreen = SubScreen.CartCheckout },
                        onOpenNotifications = { subScreen = SubScreen.Notifications },
                        onSelectCategory = { slug ->
                            viewModel.setCategoryFilter(slug)
                            currentTab = MainTab.EXPLORE
                        },
                        onSelectProvince = { viewModel.setProvinceFilter(it) },
                        onProductClick = { subScreen = SubScreen.ProductDetail(it.id) },
                        onToggleFavorite = { prod, fav -> viewModel.toggleFavorite(prod, fav) },
                        onOpenSellerHub = { currentTab = MainTab.SELL },
                        onExploreAll = { currentTab = MainTab.EXPLORE }
                    )

                    MainTab.EXPLORE -> ExploreScreen(
                        products = filteredProducts,
                        categories = categories,
                        favoriteIds = favoriteIds,
                        searchQuery = searchQuery,
                        selectedCategory = selectedCategory,
                        selectedProvince = selectedProvince,
                        selectedCondition = selectedCondition,
                        sortOption = sortOption,
                        columns = gridColumns,
                        isLoading = productsState is UiState.Loading,
                        onSearchQueryChange = { viewModel.setSearchQuery(it) },
                        onSelectCategory = { viewModel.setCategoryFilter(it) },
                        onSelectProvince = { viewModel.setProvinceFilter(it) },
                        onSelectCondition = { viewModel.setConditionFilter(it) },
                        onSelectSort = { viewModel.setSortOption(it) },
                        onClearFilters = { viewModel.clearFilters() },
                        onProductClick = { subScreen = SubScreen.ProductDetail(it.id) },
                        onToggleFavorite = { prod, fav -> viewModel.toggleFavorite(prod, fav) }
                    )

                    MainTab.SELL -> SellerHubScreen(
                        currentUserId = user.uid,
                        userProfile = userProfile,
                        sellerProfile = mySellerProfile,
                        myProducts = myProducts,
                        sellerOrders = sellerOrders,
                        categories = categories,
                        monetization = monetization,
                        isBusy = isBusy,
                        onActivateSeller = { name, prov, mun, bio -> viewModel.activateSellerStore(name, prov, mun, bio) },
                        onSaveProduct = { id, sName, title, desc, price, cmp, cat, cond, prov, mun, stock, imgs, promo, status, onDone ->
                            viewModel.saveProduct(id, sName, title, desc, price, cmp, cat, cond, prov, mun, stock, imgs, promo, status) { _ -> onDone() }
                        },
                        onToggleProductStatus = { prod ->
                            val next = if (prod.status == "ATIVO") "PAUSADO" else "ATIVO"
                            viewModel.updateProductStatus(prod.id, next)
                        },
                        onDeleteProduct = { viewModel.deleteProduct(it) },
                        onUpdateOrderStatus = { id, status -> viewModel.updateOrderStatus(id, status) }
                    )

                    MainTab.CHAT -> ChatListScreen(
                        conversations = conversations,
                        currentUserId = user.uid,
                        isLoading = conversationsState is UiState.Loading,
                        onOpenConversation = { subScreen = SubScreen.ChatRoom(it.id) },
                        onExplore = { currentTab = MainTab.EXPLORE }
                    )

                    MainTab.PROFILE -> ProfileScreen(
                        userProfile = userProfile,
                        userEmail = user.email ?: "",
                        isAdmin = isAdmin,
                        themeMode = themeMode,
                        ordersCount = buyerOrders.size,
                        favoritesCount = favorites.size,
                        cartCount = cartTotalItems,
                        onSetThemeMode = onSetThemeMode,
                        onSaveProfile = { name, phone, prov, mun -> viewModel.updateProfile(name, phone, prov, mun) },
                        onOpenOrders = { subScreen = SubScreen.Orders },
                        onOpenFavorites = { subScreen = SubScreen.Favorites },
                        onOpenCart = { subScreen = SubScreen.CartCheckout },
                        onOpenNotifications = { subScreen = SubScreen.Notifications },
                        onOpenSellerHub = { currentTab = MainTab.SELL },
                        onOpenAdminDashboard = { subScreen = SubScreen.AdminDashboard },
                        onSignOut = {
                            signOutUser(credentialManager, scope)
                        }
                    )
                }
                }
            }
            }
            }
        }
        }

        BusyActionOverlay(
            visible = isBusy,
            message = "A processar pedido..."
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 84.dp)
        )
    }
}

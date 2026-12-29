package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppNotification
import com.example.data.CartItem
import com.example.data.CategoryItem
import com.example.data.Conversation
import com.example.data.DEFAULT_CATEGORIES
import com.example.data.FavoriteItem
import com.example.data.MonetizationConfig
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.PaymentMethod
import com.example.data.PaymentStatus
import com.example.data.Product
import com.example.data.ProductCondition
import com.example.data.PromotionType
import com.example.data.ReportItem
import com.example.data.ReportStatus
import com.example.data.Review
import com.example.data.SellerPlan
import com.example.data.SellerProfile
import com.example.data.MarketplaceRepository
import com.example.data.UserProfile
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SortOption(val label: String) {
    RECENT("Mais recentes"),
    PRICE_ASC("Menor preço"),
    PRICE_DESC("Maior preço"),
    BEST_SELLING("Mais vendidos")
}

class MarketplaceViewModel(
    private val repository: MarketplaceRepository,
    val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String,
    private val initialEmailVerified: Boolean,
    private val initialPhotoUrl: String
) : ViewModel() {

    private companion object {
        const val TAG = "MarketplaceVM"
        const val STOP_TIMEOUT = 5000L
    }

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Erro ao carregar $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
                initialValue = UiState.Loading
            )

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage = _toastMessage.asSharedFlow()

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    // Search & filter state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()

    private val _selectedProvince = MutableStateFlow<String?>(null)
    val selectedProvince: StateFlow<String?> = _selectedProvince.asStateFlow()

    private val _selectedCondition = MutableStateFlow<ProductCondition?>(null)
    val selectedCondition: StateFlow<ProductCondition?> = _selectedCondition.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.RECENT)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    // Reactive Firestore streams
    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiState("perfil")

    val sellers: StateFlow<UiState<List<SellerProfile>>> =
        repository.observeSellers(currentUserId).toUiState("vendedores")

    val products: StateFlow<UiState<List<Product>>> =
        repository.observeProducts(currentUserId).toUiState("produtos")

    val favorites: StateFlow<UiState<List<FavoriteItem>>> =
        repository.observeFavorites(currentUserId).toUiState("favoritos")

    val cart: StateFlow<UiState<List<CartItem>>> =
        repository.observeCart(currentUserId).toUiState("carrinho")

    val myOrders: StateFlow<UiState<List<Order>>> =
        repository.observeMyOrders(currentUserId).toUiState("encomendas")

    val conversations: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId).toUiState("conversas")

    val notifications: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).toUiState("notificações")

    val reviews: StateFlow<UiState<List<Review>>> =
        repository.observeAllReviews(currentUserId).toUiState("avaliações")

    val monetizationConfig: StateFlow<UiState<MonetizationConfig>> =
        repository.observeMonetizationConfig(currentUserId).toUiState("monetização")

    val firestoreCategories: StateFlow<UiState<List<CategoryItem>>> =
        repository.observeCategories(currentUserId).toUiState("categorias")

    // Merged active categories (uses Firestore overrides if configured, else 12 default Angolan categories)
    val activeCategories: StateFlow<List<CategoryItem>> = firestoreCategories.map { state ->
        val remote = (state as? UiState.Success)?.data.orEmpty()
        if (remote.isNotEmpty()) {
            remote.filter { it.active }.sortedBy { it.sortOrder }
        } else {
            DEFAULT_CATEGORIES.map {
                CategoryItem(
                    id = it.slug,
                    slug = it.slug,
                    name = it.name,
                    iconKey = it.iconKey,
                    sortOrder = it.sortOrder.toLong(),
                    active = true
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), DEFAULT_CATEGORIES.map {
        CategoryItem(id = it.slug, slug = it.slug, name = it.name, iconKey = it.iconKey, sortOrder = it.sortOrder.toLong(), active = true)
    })

    // Filtered products for Explore / Search
    val filteredProducts: StateFlow<List<Product>> = combine(
        products, searchQuery, selectedCategory, selectedProvince, selectedCondition, sortOption
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        val state = arr[0] as UiState<List<Product>>
        val query = (arr[1] as String).trim().lowercase()
        val category = arr[2] as String?
        val province = arr[3] as String?
        val condition = arr[4] as ProductCondition?
        val sort = arr[5] as SortOption

        val list = (state as? UiState.Success)?.data.orEmpty()
            .filter { it.status == "ATIVO" }
            .filter { p ->
                query.isBlank() ||
                    p.title.lowercase().contains(query) ||
                    p.description.lowercase().contains(query) ||
                    p.sellerName.lowercase().contains(query) ||
                    p.province.lowercase().contains(query) ||
                    p.municipality.lowercase().contains(query)
            }
            .filter { p -> category == null || p.categoryId == category }
            .filter { p -> province == null || p.province.equals(province, ignoreCase = true) }
            .filter { p -> condition == null || p.condition == condition.name }

        when (sort) {
            SortOption.RECENT -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            SortOption.PRICE_ASC -> list.sortedBy { it.priceKz }
            SortOption.PRICE_DESC -> list.sortedByDescending { it.priceKz }
            SortOption.BEST_SELLING -> list.sortedByDescending { it.salesCount }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    // Admin streams (started lazily only after verified admin check passes)
    private val _adminUsers = MutableStateFlow<UiState<List<UserProfile>>>(UiState.Loading)
    val adminUsers: StateFlow<UiState<List<UserProfile>>> = _adminUsers.asStateFlow()

    private val _adminOrders = MutableStateFlow<UiState<List<Order>>>(UiState.Loading)
    val adminOrders: StateFlow<UiState<List<Order>>> = _adminOrders.asStateFlow()

    private val _adminReports = MutableStateFlow<UiState<List<ReportItem>>>(UiState.Loading)
    val adminReports: StateFlow<UiState<List<ReportItem>>> = _adminReports.asStateFlow()

    private var adminStreamsStarted = false

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                uid = currentUserId,
                displayName = initialDisplayName,
                email = initialEmail,
                photoUrl = initialPhotoUrl
            )
            val adminFlag = repository.checkIsAdmin(currentUserId, initialEmail, initialEmailVerified)
            _isAdmin.value = adminFlag
        }
    }

    fun startAdminStreamsIfAuthorized() {
        if (!_isAdmin.value || adminStreamsStarted) return
        adminStreamsStarted = true
        viewModelScope.launch {
            repository.observeAllUsersForAdmin(currentUserId)
                .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
                .catch { e ->
                    if (e is CancellationException && e.cause !is FirebaseFirestoreException) throw e
                    emit(UiState.Error(e.message ?: "Erro ao carregar utilizadores"))
                }
                .collect { _adminUsers.value = it }
        }
        viewModelScope.launch {
            repository.observeAllOrdersForAdmin(currentUserId)
                .map<List<Order>, UiState<List<Order>>> { UiState.Success(it) }
                .catch { e ->
                    if (e is CancellationException && e.cause !is FirebaseFirestoreException) throw e
                    emit(UiState.Error(e.message ?: "Erro ao carregar encomendas"))
                }
                .collect { _adminOrders.value = it }
        }
        viewModelScope.launch {
            repository.observeAllReportsForAdmin(currentUserId)
                .map<List<ReportItem>, UiState<List<ReportItem>>> { UiState.Success(it) }
                .catch { e ->
                    if (e is CancellationException && e.cause !is FirebaseFirestoreException) throw e
                    emit(UiState.Error(e.message ?: "Erro ao carregar denúncias"))
                }
                .collect { _adminReports.value = it }
        }
    }

    // --- FILTERS ---
    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setCategoryFilter(slug: String?) { _selectedCategory.value = slug }
    fun setProvinceFilter(province: String?) { _selectedProvince.value = province }
    fun setConditionFilter(condition: ProductCondition?) { _selectedCondition.value = condition }
    fun setSortOption(option: SortOption) { _sortOption.value = option }
    fun clearFilters() {
        _searchQuery.value = ""
        _selectedCategory.value = null
        _selectedProvince.value = null
        _selectedCondition.value = null
        _sortOption.value = SortOption.RECENT
    }

    // --- PROFILE & SELLER ACTIONS ---
    fun updateProfile(name: String, phone: String, province: String, municipality: String) {
        runAction("Perfil atualizado com sucesso.") {
            repository.updateUserProfile(currentUserId, name, phone, province, municipality)
        }
    }

    fun activateSellerStore(storeName: String, province: String, municipality: String, bio: String) {
        runAction("Conta de vendedor ativada!") {
            repository.activateOrUpdateSeller(currentUserId, storeName, province, municipality, bio)
        }
    }

    fun saveProduct(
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
        status: String = "ATIVO",
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveProduct(
                existingId = existingId,
                sellerId = currentUserId,
                sellerName = sellerName,
                title = title,
                description = description,
                priceKz = priceKz,
                compareAtPriceKz = compareAtPriceKz,
                categoryId = categoryId,
                condition = condition,
                province = province,
                municipality = municipality,
                stockQuantity = stockQuantity,
                imageUrls = imageUrls,
                promotionType = promotionType,
                status = status
            )
            _isBusy.value = false
            res.onSuccess { id ->
                _toastMessage.tryEmit(if (existingId.isNullOrBlank()) "Anúncio publicado!" else "Anúncio atualizado!")
                onSuccess(id)
            }.onFailure { e ->
                _toastMessage.tryEmit(e.message ?: "Erro ao guardar anúncio.")
            }
        }
    }

    fun updateProductStatus(productId: String, status: String) {
        runAction("Estado do anúncio atualizado.") {
            repository.updateProductStatus(productId, status)
        }
    }

    fun deleteProduct(productId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteProduct(productId)
                .onSuccess {
                    _toastMessage.tryEmit("Anúncio eliminado.")
                    onDone()
                }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Erro ao eliminar.") }
            _isBusy.value = false
        }
    }

    // --- FAVORITES & CART ---
    fun toggleFavorite(product: Product, currentlyFav: Boolean) {
        viewModelScope.launch {
            repository.toggleFavorite(currentUserId, product, currentlyFav)
                .onSuccess {
                    _toastMessage.tryEmit(if (currentlyFav) "Removido dos favoritos." else "Adicionado aos favoritos.")
                }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Erro nos favoritos.") }
        }
    }

    fun addToCart(product: Product, qty: Long = 1L) {
        viewModelScope.launch {
            repository.addToCart(currentUserId, product, qty)
                .onSuccess { _toastMessage.tryEmit("Adicionado ao carrinho.") }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Erro ao adicionar ao carrinho.") }
        }
    }

    fun updateCartQuantity(item: CartItem, newQty: Long) {
        viewModelScope.launch {
            repository.updateCartQuantity(currentUserId, item, newQty)
                .onFailure { _toastMessage.tryEmit(it.message ?: "Erro ao atualizar quantidade.") }
        }
    }

    // --- ORDERS & REVIEWS ---
    fun placeOrder(
        buyerName: String,
        cartItems: List<CartItem>,
        paymentMethod: PaymentMethod,
        deliveryProvince: String,
        deliveryAddress: String,
        deliveryPhone: String,
        notes: String,
        commissionRatePct: Double,
        onOrderCreated: (List<String>) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.createOrdersFromCart(
                buyerId = currentUserId,
                buyerName = buyerName,
                cartItems = cartItems,
                paymentMethod = paymentMethod,
                deliveryProvince = deliveryProvince,
                deliveryAddress = deliveryAddress,
                deliveryPhone = deliveryPhone,
                notes = notes,
                commissionRatePct = commissionRatePct
            ).onSuccess { ids ->
                _toastMessage.tryEmit("Encomenda criada! Aguarda confirmação do servidor.")
                onOrderCreated(ids)
            }.onFailure {
                _toastMessage.tryEmit(it.message ?: "Erro ao criar encomenda.")
            }
            _isBusy.value = false
        }
    }

    fun updateOrderStatus(orderId: String, status: OrderStatus) {
        runAction("Estado da encomenda atualizado para ${status.label}.") {
            repository.updateOrderStatus(orderId, status)
        }
    }

    fun submitReview(
        reviewerName: String,
        sellerId: String,
        productId: String,
        orderId: String,
        rating: Long,
        comment: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitReview(currentUserId, reviewerName, sellerId, productId, orderId, rating, comment)
                .onSuccess {
                    _toastMessage.tryEmit("Avaliação enviada com sucesso!")
                    onDone()
                }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Erro ao enviar avaliação.") }
            _isBusy.value = false
        }
    }

    // --- CHAT ---
    fun startConversation(buyerName: String, product: Product, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.openOrCreateConversation(currentUserId, buyerName, product)
                .onSuccess { convId -> onOpened(convId) }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Erro ao abrir conversa.") }
            _isBusy.value = false
        }
    }

    // --- NOTIFICATIONS & REPORTS ---
    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationRead(currentUserId, id)
        }
    }

    fun submitReport(
        reporterName: String,
        targetType: String,
        targetId: String,
        targetTitle: String,
        reason: String,
        details: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitReport(currentUserId, reporterName, targetType, targetId, targetTitle, reason, details)
                .onSuccess {
                    _toastMessage.tryEmit("Denúncia enviada para análise da moderação.")
                    onDone()
                }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Erro ao enviar denúncia.") }
            _isBusy.value = false
        }
    }

    // --- ADMIN ACTIONS ---
    fun adminSaveMonetization(config: MonetizationConfig) {
        runAction("Configurações de monetização guardadas.") {
            repository.adminSaveMonetizationConfig(config)
        }
    }

    fun adminToggleFeatured(productId: String, featured: Boolean, status: String) {
        runAction("Anúncio atualizado pelo administrador.") {
            repository.adminUpdateProductFeatured(productId, featured, status)
        }
    }

    fun adminUpdateOrderPayment(orderId: String, paymentStatus: PaymentStatus, orderStatus: OrderStatus) {
        runAction("Pagamento/encomenda atualizados.") {
            repository.adminUpdateOrderPayment(orderId, paymentStatus, orderStatus)
        }
    }

    fun adminUpdateReport(reportId: String, status: ReportStatus) {
        runAction("Estado da denúncia atualizado.") {
            repository.adminUpdateReportStatus(reportId, status)
        }
    }

    fun adminUpdateSeller(sellerId: String, verified: Boolean, plan: SellerPlan) {
        runAction("Loja atualizada com sucesso.") {
            repository.adminToggleSellerVerificationAndPlan(sellerId, verified, plan)
        }
    }

    fun adminSaveCategory(slug: String, name: String, iconKey: String, sortOrder: Long, active: Boolean) {
        runAction("Categoria guardada com sucesso.") {
            repository.adminUpsertCategory(slug, name, iconKey, sortOrder, active)
        }
    }

    private fun runAction(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            block()
                .onSuccess { _toastMessage.tryEmit(successMessage) }
                .onFailure { _toastMessage.tryEmit(it.message ?: "Ocorreu um erro.") }
            _isBusy.value = false
        }
    }
}

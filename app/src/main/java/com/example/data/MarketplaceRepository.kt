package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class MarketplaceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Inicie sessão com Google para continuar.")

    private fun <T> Flow<T>.logSnapshotErrors(uid: String, path: String, op: OperationType): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- USER PROFILE ---
    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .logSnapshotErrors(uid, path, OperationType.GET)
        )
    }

    suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Sessão alterada." }
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Utilizador KwanzaMarket" }.take(80)
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email.trim().take(160),
                    "province" to "Luanda",
                    "photoUrl" to photoUrl.trim().take(500),
                    "sellerEnabled" to false,
                    "sellerPlan" to SellerPlan.GRATUITO.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        uid: String,
        displayName: String,
        phone: String,
        province: String,
        municipality: String
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            val safeName = displayName.trim()
            require(safeName.length in 2..80) { "O nome deve ter entre 2 e 80 caracteres." }
            require(province.trim().length in 2..60) { "Selecione uma província válida." }
            val updates = mapOf(
                "displayName" to safeName,
                "phone" to phone.trim().take(32),
                "province" to province.trim(),
                "municipality" to municipality.trim().take(80),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN CHECK ---
    suspend fun checkIsAdmin(uid: String, email: String?, emailVerified: Boolean): Boolean {
        if (email == BOOTSTRAPPED_ADMIN_EMAIL && emailVerified) return true
        return try {
            db.collection("admins").document(uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    // --- SELLERS ---
    fun observeSellers(uid: String): Flow<List<SellerProfile>> =
        db.collection("sellers")
            .snapshots()
            .map { snap -> snap.toObjects(SellerProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logSnapshotErrors(uid, "sellers", OperationType.LIST)

    suspend fun activateOrUpdateSeller(
        uid: String,
        storeName: String,
        province: String,
        municipality: String,
        bio: String
    ): Result<Unit> {
        val sellerPath = "sellers/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            val cleanName = storeName.trim()
            require(cleanName.length in 2..80) { "Nome da loja deve ter entre 2 e 80 caracteres." }
            val ref = db.collection("sellers").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "ownerId" to uid,
                    "storeName" to cleanName,
                    "province" to province.trim(),
                    "municipality" to municipality.trim().take(80),
                    "bio" to bio.trim().take(400),
                    "plan" to SellerPlan.GRATUITO.name,
                    "verified" to false,
                    "ratingAvg" to 0.0,
                    "ratingCount" to 0L,
                    "activeListings" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            } else {
                ref.update(
                    mapOf(
                        "storeName" to cleanName,
                        "province" to province.trim(),
                        "municipality" to municipality.trim().take(80),
                        "bio" to bio.trim().take(400),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            db.collection("users").document(uid).update(
                mapOf(
                    "sellerEnabled" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, sellerPath)
            Result.failure(e)
        }
    }

    // --- PRODUCTS ---
    fun observeProducts(uid: String): Flow<List<Product>> =
        db.collection("products")
            .snapshots()
            .map { snap -> snap.toObjects(Product::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logSnapshotErrors(uid, "products", OperationType.LIST)

    suspend fun saveProduct(
        existingId: String?,
        sellerId: String,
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
        status: String = "ATIVO"
    ): Result<String> {
        val docRef = if (existingId.isNullOrBlank()) db.collection("products").document()
        else db.collection("products").document(existingId)
        return try {
            val uid = requireUserId()
            check(uid == sellerId)
            require(title.trim().length in 3..120) { "Título deve ter entre 3 e 120 caracteres." }
            require(description.trim().length in 10..2000) { "Descrição deve ter pelo menos 10 caracteres." }
            require(priceKz > 0L) { "Informe um preço válido em kwanzas (Kz)." }
            require(stockQuantity >= 0L) { "Quantidade disponível inválida." }
            require(imageUrls.size <= 4) { "Máximo de 4 fotografias por anúncio." }

            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "sellerId" to uid,
                    "sellerName" to sellerName.trim().ifBlank { "Vendedor" }.take(80),
                    "title" to title.trim(),
                    "description" to description.trim(),
                    "priceKz" to priceKz,
                    "compareAtPriceKz" to compareAtPriceKz.coerceAtLeast(0L),
                    "categoryId" to categoryId.trim(),
                    "condition" to condition.name,
                    "province" to province.trim(),
                    "municipality" to municipality.trim().take(80),
                    "stockQuantity" to stockQuantity,
                    "imageUrls" to imageUrls.take(4),
                    "status" to "ATIVO",
                    "featured" to false,
                    "promotionType" to promotionType.name,
                    "salesCount" to 0L,
                    "viewsCount" to 0L,
                    "ratingAvg" to 0.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "sellerName" to sellerName.trim().ifBlank { "Vendedor" }.take(80),
                    "title" to title.trim(),
                    "description" to description.trim(),
                    "priceKz" to priceKz,
                    "compareAtPriceKz" to compareAtPriceKz.coerceAtLeast(0L),
                    "categoryId" to categoryId.trim(),
                    "condition" to condition.name,
                    "province" to province.trim(),
                    "municipality" to municipality.trim().take(80),
                    "stockQuantity" to stockQuantity,
                    "imageUrls" to imageUrls.take(4),
                    "status" to status,
                    "promotionType" to promotionType.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateProductStatus(productId: String, status: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            require(productId.isNotBlank())
            db.collection("products").document(productId).update(
                mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            require(productId.isNotBlank())
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- FAVORITES ---
    fun observeFavorites(uid: String): Flow<List<FavoriteItem>> =
        db.collection("users").document(uid).collection("favorites")
            .snapshots()
            .map { snap -> snap.toObjects(FavoriteItem::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logSnapshotErrors(uid, "users/$uid/favorites", OperationType.LIST)

    suspend fun toggleFavorite(uid: String, product: Product, currentlyFavorite: Boolean): Result<Unit> {
        val ref = db.collection("users").document(uid).collection("favorites").document(product.id)
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            if (currentlyFavorite) {
                ref.delete().await()
            } else {
                val payload = mapOf<String, Any?>(
                    "productId" to product.id,
                    "title" to product.title.take(120),
                    "priceKz" to product.priceKz,
                    "province" to product.province,
                    "thumbnail" to product.imageUrls.firstOrNull().orEmpty(),
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    // --- CART ---
    fun observeCart(uid: String): Flow<List<CartItem>> =
        db.collection("users").document(uid).collection("cart")
            .snapshots()
            .map { snap -> snap.toObjects(CartItem::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logSnapshotErrors(uid, "users/$uid/cart", OperationType.LIST)

    suspend fun addToCart(uid: String, product: Product, deltaQty: Long = 1L): Result<Unit> {
        val ref = db.collection("users").document(uid).collection("cart").document(product.id)
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            require(product.stockQuantity > 0L) { "Produto sem stock disponível." }
            val snap = ref.get().await()
            if (snap.exists()) {
                val currentQty = snap.getLong("quantity") ?: 1L
                val newQty = (currentQty + deltaQty).coerceIn(1L, product.stockQuantity.coerceAtMost(999L))
                ref.update(
                    mapOf(
                        "quantity" to newQty,
                        "stockAvailable" to product.stockQuantity,
                        "priceKz" to product.priceKz,
                        "title" to product.title.take(120),
                        "thumbnail" to product.imageUrls.firstOrNull().orEmpty(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val qty = deltaQty.coerceIn(1L, product.stockQuantity.coerceAtMost(999L))
                val payload = mapOf(
                    "productId" to product.id,
                    "sellerId" to product.sellerId,
                    "sellerName" to product.sellerName.take(80),
                    "title" to product.title.take(120),
                    "priceKz" to product.priceKz,
                    "quantity" to qty,
                    "stockAvailable" to product.stockQuantity,
                    "thumbnail" to product.imageUrls.firstOrNull().orEmpty(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun updateCartQuantity(uid: String, item: CartItem, newQuantity: Long): Result<Unit> {
        val ref = db.collection("users").document(uid).collection("cart").document(item.productId)
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            if (newQuantity <= 0L) {
                ref.delete().await()
            } else {
                val clamped = newQuantity.coerceIn(1L, item.stockAvailable.coerceAtMost(999L))
                ref.update(
                    mapOf(
                        "quantity" to clamped,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun clearCart(uid: String, items: List<CartItem>): Result<Unit> {
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            val batch = db.batch()
            items.forEach { item ->
                batch.delete(db.collection("users").document(uid).collection("cart").document(item.productId))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/cart")
            Result.failure(e)
        }
    }

    // --- ORDERS ---
    fun observeMyOrders(uid: String): Flow<List<Order>> =
        db.collection("orders")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snap -> snap.toObjects(Order::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logSnapshotErrors(uid, "orders", OperationType.LIST)

    suspend fun createOrdersFromCart(
        buyerId: String,
        buyerName: String,
        cartItems: List<CartItem>,
        paymentMethod: PaymentMethod,
        deliveryProvince: String,
        deliveryAddress: String,
        deliveryPhone: String,
        notes: String,
        commissionRatePct: Double
    ): Result<List<String>> {
        return try {
            val currentUid = requireUserId()
            check(currentUid == buyerId)
            require(cartItems.isNotEmpty()) { "O carrinho está vazio." }
            require(deliveryAddress.trim().length >= 4) { "Informe o endereço completo de entrega." }
            require(deliveryPhone.trim().length >= 6) { "Informe um telefone de contacto válido." }

            val grouped = cartItems.groupBy { it.sellerId }
            val createdIds = mutableListOf<String>()
            val batch = db.batch()

            grouped.forEach { (sellerId, sellerItems) ->
                val orderRef = db.collection("orders").document()
                val subtotal = sellerItems.sumOf { it.priceKz * it.quantity }
                val commissionKz = kotlin.math.round(subtotal * (commissionRatePct / 100.0)).toLong().coerceAtLeast(0L)
                val shortCode = UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
                val paymentRef = when (paymentMethod) {
                    PaymentMethod.MULTICAIXA_EXPRESS -> "MCX-$shortCode"
                    PaymentMethod.REFERENCIA_MULTICAIXA -> "REF-AO-$shortCode"
                    PaymentMethod.TRANSFERENCIA_BANCARIA -> "TRF-$shortCode"
                    PaymentMethod.PAGAMENTO_NA_ENTREGA -> "ENT-$shortCode"
                }
                val itemMaps = sellerItems.map { item ->
                    mapOf(
                        "productId" to item.productId,
                        "title" to item.title.take(120),
                        "priceKz" to item.priceKz,
                        "quantity" to item.quantity
                    )
                }
                val participants = listOf(buyerId, sellerId).distinct()
                val validParticipants = if (participants.size == 2) participants else listOf(buyerId, sellerId)

                val payload = mapOf(
                    "buyerId" to buyerId,
                    "buyerName" to buyerName.trim().ifBlank { "Comprador" }.take(80),
                    "sellerId" to sellerId,
                    "sellerName" to (sellerItems.firstOrNull()?.sellerName ?: "Vendedor").take(80),
                    "participantIds" to validParticipants,
                    "items" to itemMaps,
                    "subtotalKz" to subtotal,
                    "commissionRatePct" to commissionRatePct,
                    "commissionKz" to commissionKz,
                    "totalKz" to subtotal,
                    "paymentMethod" to paymentMethod.name,
                    "paymentStatus" to PaymentStatus.PENDENTE_SERVIDOR.name,
                    "paymentReference" to paymentRef,
                    "deliveryProvince" to deliveryProvince.trim(),
                    "deliveryAddress" to deliveryAddress.trim().take(240),
                    "deliveryPhone" to deliveryPhone.trim().take(32),
                    "orderStatus" to OrderStatus.AGUARDANDO_PAGAMENTO.name,
                    "notes" to notes.trim().take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(orderRef, payload)
                createdIds.add(orderRef.id)
            }

            // Clear cart atomically with order creation
            cartItems.forEach { item ->
                batch.delete(db.collection("users").document(buyerId).collection("cart").document(item.productId))
            }

            // Add confirmation notification for buyer
            val notifRef = db.collection("users").document(buyerId).collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "title" to "Encomenda registada",
                    "body" to "${createdIds.size} encomenda(s) aguardando confirmação segura do servidor de pagamentos.",
                    "type" to "ENCOMENDA",
                    "referenceId" to createdIds.first(),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(createdIds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "orders")
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(orderId: String, newStatus: OrderStatus): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            db.collection("orders").document(orderId).update(
                mapOf(
                    "orderStatus" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- REVIEWS ---
    fun observeReviewsForSeller(uid: String, sellerId: String): Flow<List<Review>> =
        db.collection("reviews")
            .whereEqualTo("sellerId", sellerId)
            .snapshots()
            .map { snap -> snap.toObjects(Review::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logSnapshotErrors(uid, "reviews", OperationType.LIST)

    fun observeAllReviews(uid: String): Flow<List<Review>> =
        db.collection("reviews")
            .snapshots()
            .map { snap -> snap.toObjects(Review::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logSnapshotErrors(uid, "reviews", OperationType.LIST)

    suspend fun submitReview(
        reviewerId: String,
        reviewerName: String,
        sellerId: String,
        productId: String,
        orderId: String,
        rating: Long,
        comment: String
    ): Result<Unit> {
        val docRef = db.collection("reviews").document()
        return try {
            val currentUid = requireUserId()
            check(currentUid == reviewerId)
            require(rating in 1L..5L) { "A avaliação deve ser entre 1 e 5 estrelas." }
            require(comment.trim().length in 3..600) { "O comentário deve ter entre 3 e 600 caracteres." }
            docRef.set(
                mapOf(
                    "reviewerId" to reviewerId,
                    "reviewerName" to reviewerName.trim().ifBlank { "Comprador" }.take(80),
                    "sellerId" to sellerId,
                    "productId" to productId,
                    "orderId" to orderId,
                    "rating" to rating,
                    "comment" to comment.trim(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    // --- CONVERSATIONS & CHAT ---
    fun observeConversations(uid: String): Flow<List<Conversation>> =
        db.collection("conversations")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snap -> snap.toObjects(Conversation::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logSnapshotErrors(uid, "conversations", OperationType.LIST)

    fun observeMessages(uid: String, conversationId: String): Flow<List<ChatMessage>> =
        db.collection("conversations").document(conversationId).collection("messages")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snap -> snap.toObjects(ChatMessage::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logSnapshotErrors(uid, "conversations/$conversationId/messages", OperationType.LIST)

    suspend fun openOrCreateConversation(
        buyerId: String,
        buyerName: String,
        product: Product
    ): Result<String> {
        return try {
            val currentUid = requireUserId()
            check(currentUid == buyerId)
            require(buyerId != product.sellerId) { "Não pode iniciar conversa consigo próprio." }
            val convId = "${buyerId}_${product.sellerId}_${product.id}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            val ref = db.collection("conversations").document(convId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "buyerId" to buyerId,
                    "buyerName" to buyerName.trim().ifBlank { "Comprador" }.take(80),
                    "sellerId" to product.sellerId,
                    "sellerName" to product.sellerName.trim().ifBlank { "Vendedor" }.take(80),
                    "participantIds" to listOf(buyerId, product.sellerId),
                    "productId" to product.id,
                    "productTitle" to product.title.take(120),
                    "productPriceKz" to product.priceKz,
                    "lastMessage" to "Conversa iniciada sobre ${product.title.take(60)}",
                    "lastSenderId" to buyerId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "conversations")
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversation: Conversation,
        senderId: String,
        senderName: String,
        text: String
    ): Result<Unit> {
        val convRef = db.collection("conversations").document(conversation.id)
        val msgRef = convRef.collection("messages").document()
        return try {
            val currentUid = requireUserId()
            check(currentUid == senderId)
            val cleanText = text.trim()
            require(cleanText.length in 1..1000) { "A mensagem deve ter entre 1 e 1000 caracteres." }
            msgRef.set(
                mapOf(
                    "senderId" to senderId,
                    "senderName" to senderName.trim().ifBlank { "Utilizador" }.take(80),
                    "participantIds" to conversation.participantIds,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            convRef.update(
                mapOf(
                    "lastMessage" to cleanText.take(1000),
                    "lastSenderId" to senderId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgRef.path)
            Result.failure(e)
        }
    }

    // --- NOTIFICATIONS ---
    fun observeNotifications(uid: String): Flow<List<AppNotification>> =
        db.collection("users").document(uid).collection("notifications")
            .snapshots()
            .map { snap -> snap.toObjects(AppNotification::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logSnapshotErrors(uid, "users/$uid/notifications", OperationType.LIST)

    suspend fun markNotificationRead(uid: String, notificationId: String): Result<Unit> {
        val path = "users/$uid/notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .update(mapOf("read" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- REPORTS ---
    suspend fun submitReport(
        reporterId: String,
        reporterName: String,
        targetType: String,
        targetId: String,
        targetTitle: String,
        reason: String,
        details: String
    ): Result<Unit> {
        val ref = db.collection("reports").document()
        return try {
            val currentUid = requireUserId()
            check(currentUid == reporterId)
            require(reason.trim().length in 3..120) { "Informe o motivo da denúncia." }
            val payload = mapOf(
                "reporterId" to reporterId,
                "reporterName" to reporterName.trim().ifBlank { "Utilizador" }.take(80),
                "targetType" to targetType,
                "targetId" to targetId,
                "targetTitle" to targetTitle.take(120),
                "reason" to reason.trim(),
                "details" to details.trim().take(600),
                "status" to ReportStatus.ABERTA.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    // --- PLATFORM CONFIG & CATEGORIES ---
    fun observeMonetizationConfig(uid: String): Flow<MonetizationConfig> =
        db.collection("platform_config").document("monetization")
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(MonetizationConfig::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: MonetizationConfig()
                else MonetizationConfig()
            }
            .logSnapshotErrors(uid, "platform_config/monetization", OperationType.GET)

    fun observeCategories(uid: String): Flow<List<CategoryItem>> =
        db.collection("categories")
            .snapshots()
            .map { snap -> snap.toObjects(CategoryItem::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logSnapshotErrors(uid, "categories", OperationType.LIST)

    // --- ADMIN OPERATIONS ---
    fun observeAllUsersForAdmin(uid: String): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snap -> snap.toObjects(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logSnapshotErrors(uid, "users", OperationType.LIST)

    fun observeAllOrdersForAdmin(uid: String): Flow<List<Order>> =
        db.collection("orders")
            .snapshots()
            .map { snap -> snap.toObjects(Order::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logSnapshotErrors(uid, "orders", OperationType.LIST)

    fun observeAllReportsForAdmin(uid: String): Flow<List<ReportItem>> =
        db.collection("reports")
            .snapshots()
            .map { snap -> snap.toObjects(ReportItem::class.java, ServerTimestampBehavior.ESTIMATE) }
            .logSnapshotErrors(uid, "reports", OperationType.LIST)

    suspend fun adminSaveMonetizationConfig(config: MonetizationConfig): Result<Unit> {
        val path = "platform_config/monetization"
        return try {
            val uid = requireUserId()
            db.collection("platform_config").document("monetization").set(
                mapOf(
                    "commissionRatePct" to config.commissionRatePct.coerceIn(0.0, 35.0),
                    "premiumAdFeeKz" to config.premiumAdFeeKz.coerceAtLeast(0L),
                    "featuredHomeFeeKz" to config.featuredHomeFeeKz.coerceAtLeast(0L),
                    "proSellerMonthlyFeeKz" to config.proSellerMonthlyFeeKz.coerceAtLeast(0L),
                    "businessBannerFeeKz" to config.businessBannerFeeKz.coerceAtLeast(0L),
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateProductFeatured(productId: String, featured: Boolean, status: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            db.collection("products").document(productId).update(
                mapOf(
                    "featured" to featured,
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateOrderPayment(orderId: String, paymentStatus: PaymentStatus, orderStatus: OrderStatus): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            db.collection("orders").document(orderId).update(
                mapOf(
                    "paymentStatus" to paymentStatus.name,
                    "orderStatus" to orderStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateReportStatus(reportId: String, status: ReportStatus): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUserId()
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminToggleSellerVerificationAndPlan(sellerId: String, verified: Boolean, plan: SellerPlan): Result<Unit> {
        val sellerPath = "sellers/$sellerId"
        return try {
            requireUserId()
            db.collection("sellers").document(sellerId).update(
                mapOf(
                    "verified" to verified,
                    "plan" to plan.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("users").document(sellerId).update(
                mapOf(
                    "sellerPlan" to plan.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, sellerPath)
            Result.failure(e)
        }
    }

    suspend fun adminUpsertCategory(slug: String, name: String, iconKey: String, sortOrder: Long, active: Boolean): Result<Unit> {
        val safeSlug = slug.trim().lowercase().replace(Regex("[^a-z0-9_\\-]"), "_").take(60)
        val path = "categories/$safeSlug"
        return try {
            requireUserId()
            require(safeSlug.length >= 2) { "Identificador inválido." }
            val ref = db.collection("categories").document(safeSlug)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "slug" to safeSlug,
                        "name" to name.trim().take(60),
                        "iconKey" to iconKey.trim().take(40),
                        "sortOrder" to sortOrder,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "slug" to safeSlug,
                        "name" to name.trim().take(60),
                        "iconKey" to iconKey.trim().take(40),
                        "sortOrder" to sortOrder,
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}

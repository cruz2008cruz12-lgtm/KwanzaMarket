package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// --- ANGOLA CONSTANTS ---
val ANGOLA_PROVINCES = listOf(
    "Luanda", "Benguela", "Huambo", "Huíla", "Cabinda", "Cuanza Sul",
    "Cuanza Norte", "Malanje", "Namibe", "Uíge", "Bié", "Lunda Norte",
    "Lunda Sul", "Moxico", "Cunene", "Cuando Cubango", "Bengo", "Zaire"
)

data class DefaultCategoryMeta(
    val slug: String,
    val name: String,
    val iconKey: String,
    val sortOrder: Int
)

val DEFAULT_CATEGORIES = listOf(
    DefaultCategoryMeta("telemoveis", "Telemóveis e Tablets", "smartphone", 1),
    DefaultCategoryMeta("computadores", "Computadores", "laptop", 2),
    DefaultCategoryMeta("eletronicos", "Eletrónicos", "devices", 3),
    DefaultCategoryMeta("moda_masculina", "Moda Masculina", "checkroom", 4),
    DefaultCategoryMeta("moda_feminina", "Moda Feminina", "shopping_bag", 5),
    DefaultCategoryMeta("calcados", "Calçados", "hiking", 6),
    DefaultCategoryMeta("beleza", "Beleza e Cosméticos", "spa", 7),
    DefaultCategoryMeta("casa", "Casa e Decoração", "home", 8),
    DefaultCategoryMeta("automoveis", "Automóveis", "directions_car", 9),
    DefaultCategoryMeta("imoveis", "Imóveis", "apartment", 10),
    DefaultCategoryMeta("desporto", "Desporto", "fitness_center", 11),
    DefaultCategoryMeta("outros", "Outros Produtos", "category", 12),
)

const val BOOTSTRAPPED_ADMIN_EMAIL = "josedafavela12@gmail.com"

fun formatKz(amount: Long): String {
    val symbols = DecimalFormatSymbols(Locale.forLanguageTag("pt-AO")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    return "${DecimalFormat("#,###", symbols).format(amount)} Kz"
}

fun formatTimestamp(ts: Timestamp?): String {
    val date: Date = ts?.toDate() ?: return "Agora"
    return SimpleDateFormat("dd MMM, HH:mm", Locale.forLanguageTag("pt-PT")).format(date)
}

fun formatDateOnly(ts: Timestamp?): String {
    val date: Date = ts?.toDate() ?: return "Hoje"
    return SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-PT")).format(date)
}

// --- ENUMS ---
enum class ProductCondition(val label: String) {
    NOVO("Novo"),
    USADO("Usado");

    companion object {
        fun fromRaw(raw: String?): ProductCondition =
            entries.firstOrNull { it.name == raw } ?: NOVO
    }
}

enum class PromotionType(val label: String) {
    NENHUM("Padrão"),
    PREMIUM("Premium"),
    DESTAQUE("Destaque"),
    OFERTA("Oferta");

    companion object {
        fun fromRaw(raw: String?): PromotionType =
            entries.firstOrNull { it.name == raw } ?: NENHUM
    }
}

enum class SellerPlan(val label: String) {
    GRATUITO("Gratuito"),
    PRO("Pro"),
    EMPRESA("Empresa");

    companion object {
        fun fromRaw(raw: String?): SellerPlan =
            entries.firstOrNull { it.name == raw } ?: GRATUITO
    }
}

enum class PaymentMethod(val label: String, val subtitle: String) {
    MULTICAIXA_EXPRESS("Multicaixa Express", "Pedido seguro enviado via API EMIS no servidor"),
    REFERENCIA_MULTICAIXA("Referência MULTICAIXA", "Entidade e referência geradas pelo servidor"),
    TRANSFERENCIA_BANCARIA("Transferência Bancária", "Confirmação mediante comprovativo verificado"),
    PAGAMENTO_NA_ENTREGA("Pagamento na Entrega", "Acerto direto na receção com vendedor");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: MULTICAIXA_EXPRESS
    }
}

enum class PaymentStatus(val label: String) {
    PENDENTE_SERVIDOR("Pendente de confirmação do servidor"),
    AGUARDANDO_COMPROVATIVO("Aguardando comprovativo"),
    CONFIRMADO_SERVIDOR("Confirmado pelo servidor"),
    REJEITADO("Pagamento rejeitado");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDENTE_SERVIDOR
    }
}

enum class OrderStatus(val label: String) {
    AGUARDANDO_PAGAMENTO("Aguardando pagamento"),
    CONFIRMADO("Confirmado"),
    ENVIADO("Enviado"),
    ENTREGUE("Entregue"),
    CANCELADO("Cancelado");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: AGUARDANDO_PAGAMENTO
    }
}

enum class ReportStatus(val label: String) {
    ABERTA("Aberta"),
    EM_ANALISE("Em análise"),
    RESOLVIDA("Resolvida"),
    DESCARTADA("Descartada");

    companion object {
        fun fromRaw(raw: String?): ReportStatus =
            entries.firstOrNull { it.name == raw } ?: ABERTA
    }
}

// --- FIRESTORE DATA MODELS ---
@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val province: String = "Luanda",
    val municipality: String = "",
    val photoUrl: String = "",
    val sellerEnabled: Boolean = false,
    val sellerPlan: String = SellerPlan.GRATUITO.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SellerProfile(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val storeName: String = "",
    val province: String = "Luanda",
    val municipality: String = "",
    val bio: String = "",
    val plan: String = SellerPlan.GRATUITO.name,
    val verified: Boolean = false,
    val ratingAvg: Double = 0.0,
    val ratingCount: Long = 0L,
    val activeListings: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val title: String = "",
    val description: String = "",
    val priceKz: Long = 0L,
    val compareAtPriceKz: Long = 0L,
    val categoryId: String = "outros",
    val condition: String = ProductCondition.NOVO.name,
    val province: String = "Luanda",
    val municipality: String = "",
    val stockQuantity: Long = 1L,
    val imageUrls: List<String> = emptyList(),
    val status: String = "ATIVO",
    val featured: Boolean = false,
    val promotionType: String = PromotionType.NENHUM.name,
    val salesCount: Long = 0L,
    val viewsCount: Long = 0L,
    val ratingAvg: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    val title: String = "",
    val priceKz: Long = 0L,
    val province: String = "Luanda",
    val thumbnail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CartItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val title: String = "",
    val priceKz: Long = 0L,
    val quantity: Long = 1L,
    val stockAvailable: Long = 1L,
    val thumbnail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderItemLine(
    val productId: String = "",
    val title: String = "",
    val priceKz: Long = 0L,
    val quantity: Long = 1L
)

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val participantIds: List<String> = emptyList(),
    val items: List<Map<String, Any>> = emptyList(),
    val subtotalKz: Long = 0L,
    val commissionRatePct: Double = 5.0,
    val commissionKz: Long = 0L,
    val totalKz: Long = 0L,
    val paymentMethod: String = PaymentMethod.MULTICAIXA_EXPRESS.name,
    val paymentStatus: String = PaymentStatus.PENDENTE_SERVIDOR.name,
    val paymentReference: String = "",
    val deliveryProvince: String = "Luanda",
    val deliveryAddress: String = "",
    val deliveryPhone: String = "",
    val orderStatus: String = OrderStatus.AGUARDANDO_PAGAMENTO.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedItems(): List<OrderItemLine> = items.map { raw ->
        OrderItemLine(
            productId = raw["productId"] as? String ?: "",
            title = raw["title"] as? String ?: "",
            priceKz = (raw["priceKz"] as? Number)?.toLong() ?: 0L,
            quantity = (raw["quantity"] as? Number)?.toLong() ?: 1L
        )
    }
}

@Keep
@IgnoreExtraProperties
data class Review(
    @DocumentId val id: String = "",
    val reviewerId: String = "",
    val reviewerName: String = "",
    val sellerId: String = "",
    val productId: String = "",
    val orderId: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val participantIds: List<String> = emptyList(),
    val productId: String = "",
    val productTitle: String = "",
    val productPriceKz: Long = 0L,
    val lastMessage: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val participantIds: List<String> = emptyList(),
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReportItem(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reporterName: String = "",
    val targetType: String = "PRODUTO",
    val targetId: String = "",
    val targetTitle: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = ReportStatus.ABERTA.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonetizationConfig(
    @DocumentId val id: String = "monetization",
    val commissionRatePct: Double = 5.0,
    val premiumAdFeeKz: Long = 3500L,
    val featuredHomeFeeKz: Long = 7500L,
    val proSellerMonthlyFeeKz: Long = 25000L,
    val businessBannerFeeKz: Long = 50000L,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CategoryItem(
    @DocumentId val id: String = "",
    val slug: String = "",
    val name: String = "",
    val iconKey: String = "category",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = "SISTEMA",
    val referenceId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

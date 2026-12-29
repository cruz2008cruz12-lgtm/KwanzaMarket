const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const BUYER_UID = "buyer_alice";
const SELLER_UID = "seller_bruno";
const OTHER_UID = "other_carla";
const ADMIN_EMAIL = "josedafavela12@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function past(ms = 2000) {
  return new Date(Date.now() - ms);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied everywhere", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("products").get());
  await assertFails(db.collection("users").doc(BUYER_UID).get());
  await assertFails(db.collection("orders").where("participantIds", "array-contains", BUYER_UID).get());
});

test("User profile PII isolation and anti-escalation", async () => {
  const buyerDb = testEnv.authenticatedContext(BUYER_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = past();

  await assertSucceeds(
    buyerDb.collection("users").doc(BUYER_UID).set({
      userId: BUYER_UID,
      displayName: "Alice Luanda",
      email: "alice@example.com",
      phone: "+244923000111",
      province: "Luanda",
      municipality: "Talatona",
      sellerEnabled: false,
      sellerPlan: "GRATUITO",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Other user cannot read Alice's private PII
  await assertFails(otherDb.collection("users").doc(BUYER_UID).get());

  // Alice cannot self-escalate sellerPlan
  await assertFails(
    buyerDb.collection("users").doc(BUYER_UID).update({
      sellerPlan: "PRO",
      updatedAt: past(500),
    })
  );

  // Admin with verified email can read & update plan
  await assertSucceeds(adminDb.collection("users").doc(BUYER_UID).get());
  await assertSucceeds(
    adminDb.collection("users").doc(BUYER_UID).update({
      sellerPlan: "PRO",
      updatedAt: past(500),
    })
  );

  // Unverified email spoofing as admin fails
  const spoofDb = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofDb.collection("users").doc(BUYER_UID).get());
});

test("Products: seller creates/updates own listing, rejects unauthorized edits", async () => {
  const sellerDb = testEnv.authenticatedContext(SELLER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = past();

  await assertSucceeds(
    sellerDb.collection("products").doc("prod_1").set({
      sellerId: SELLER_UID,
      sellerName: "Loja Angola Tech",
      title: "iPhone 15 Pro 256GB",
      description: "Novo selado na caixa com garantia de 12 meses em Luanda.",
      priceKz: 950000,
      compareAtPriceKz: 1050000,
      categoryId: "telemoveis",
      condition: "NOVO",
      province: "Luanda",
      municipality: "Maianga",
      stockQuantity: 5,
      imageUrls: [],
      status: "ATIVO",
      featured: false,
      promotionType: "NENHUM",
      salesCount: 0,
      viewsCount: 0,
      ratingAvg: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject ID field inside doc body (matching @DocumentId)
  await assertFails(
    sellerDb.collection("products").doc("prod_2").set({
      id: "prod_2",
      sellerId: SELLER_UID,
      sellerName: "Loja Angola Tech",
      title: "MacBook Air M2",
      description: "Excelente estado com carregador original.",
      priceKz: 1200000,
      categoryId: "computadores",
      condition: "USADO",
      province: "Luanda",
      stockQuantity: 1,
      imageUrls: [],
      status: "ATIVO",
      featured: false,
      promotionType: "NENHUM",
      salesCount: 0,
      viewsCount: 0,
      ratingAvg: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Seller cannot self-feature product
  await assertFails(
    sellerDb.collection("products").doc("prod_1").update({
      featured: true,
      updatedAt: past(500),
    })
  );

  // Other user cannot modify seller's product
  await assertFails(
    otherDb.collection("products").doc("prod_1").update({
      priceKz: 1000,
      updatedAt: past(500),
    })
  );
});

test("Orders: participant-scoped list, pending server payment status, terminal lock", async () => {
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const sellerDb = testEnv.authenticatedContext(SELLER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = past();

  await assertSucceeds(
    buyerDb.collection("orders").doc("ord_1").set({
      buyerId: BUYER_UID,
      buyerName: "Alice",
      sellerId: SELLER_UID,
      sellerName: "Bruno Tech",
      participantIds: [BUYER_UID, SELLER_UID],
      items: [{ productId: "prod_1", title: "iPhone 15", priceKz: 950000, quantity: 1 }],
      subtotalKz: 950000,
      commissionRatePct: 5,
      commissionKz: 47500,
      totalKz: 950000,
      paymentMethod: "MULTICAIXA_EXPRESS",
      paymentStatus: "PENDENTE_SERVIDOR",
      paymentReference: "KM-ORD1-REF",
      deliveryProvince: "Luanda",
      deliveryAddress: "Rua da Missao, Maianga",
      deliveryPhone: "+244923000111",
      orderStatus: "AGUARDANDO_PAGAMENTO",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Buyer & seller filtered query succeeds
  await assertSucceeds(buyerDb.collection("orders").where("participantIds", "array-contains", BUYER_UID).get());
  await assertSucceeds(sellerDb.collection("orders").where("participantIds", "array-contains", SELLER_UID).get());

  // Unfiltered list or outsider read fails
  await assertFails(otherDb.collection("orders").get());
  await assertFails(otherDb.collection("orders").doc("ord_1").get());

  // Buyer cannot spoof paymentStatus to confirmed
  await assertFails(
    buyerDb.collection("orders").doc("ord_1").update({
      paymentStatus: "CONFIRMADO_SERVIDOR",
      updatedAt: past(500),
    })
  );

  // Seller updates order status to CONFIRMADO then ENVIADO
  await assertSucceeds(
    sellerDb.collection("orders").doc("ord_1").update({
      orderStatus: "CONFIRMADO",
      updatedAt: past(500),
    })
  );
  await assertSucceeds(
    sellerDb.collection("orders").doc("ord_1").update({
      orderStatus: "ENVIADO",
      updatedAt: past(400),
    })
  );

  // Buyer marks ENVIADO -> ENTREGUE (terminal)
  await assertSucceeds(
    buyerDb.collection("orders").doc("ord_1").update({
      orderStatus: "ENTREGUE",
      updatedAt: past(300),
    })
  );

  // Terminal state blocks further non-admin edits
  await assertFails(
    sellerDb.collection("orders").doc("ord_1").update({
      orderStatus: "CANCELADO",
      updatedAt: past(200),
    })
  );
});

test("Private chat: only participants can read/send messages", async () => {
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const otherDb = testEnv.authenticatedContext(OTHER_UID).firestore();
  const now = past();

  await assertSucceeds(
    buyerDb.collection("conversations").doc("conv_1").set({
      buyerId: BUYER_UID,
      buyerName: "Alice",
      sellerId: SELLER_UID,
      sellerName: "Bruno Tech",
      participantIds: [BUYER_UID, SELLER_UID],
      productId: "prod_1",
      productTitle: "iPhone 15 Pro",
      productPriceKz: 950000,
      lastMessage: "Ainda disponivel?",
      lastSenderId: BUYER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    buyerDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").set({
      senderId: BUYER_UID,
      senderName: "Alice",
      participantIds: [BUYER_UID, SELLER_UID],
      text: "Ola, ainda esta disponivel em Luanda?",
      createdAt: now,
    })
  );

  // Outsider blocked from conversation, direct message read, unfiltered list, and spoofed query
  await assertFails(otherDb.collection("conversations").doc("conv_1").get());
  await assertFails(otherDb.collection("conversations").doc("conv_1").collection("messages").doc("msg_1").get());
  await assertFails(otherDb.collection("conversations").doc("conv_1").collection("messages").get());
  await assertFails(
    otherDb.collection("conversations").doc("conv_1").collection("messages")
      .where("participantIds", "array-contains", BUYER_UID).get()
  );
  // Buyer's properly scoped query succeeds
  await assertSucceeds(
    buyerDb.collection("conversations").doc("conv_1").collection("messages")
      .where("participantIds", "array-contains", BUYER_UID).get()
  );
});

test("Monetization config: readable by users, writable only by verified admin", async () => {
  const buyerDb = testEnv.authenticatedContext(BUYER_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", { email: ADMIN_EMAIL, email_verified: true }).firestore();

  await assertFails(
    buyerDb.collection("platform_config").doc("monetization").set({
      commissionRatePct: 0,
      premiumAdFeeKz: 0,
      featuredHomeFeeKz: 0,
      proSellerMonthlyFeeKz: 0,
      businessBannerFeeKz: 0,
      updatedBy: BUYER_UID,
      updatedAt: past(),
    })
  );

  await assertSucceeds(
    adminDb.collection("platform_config").doc("monetization").set({
      commissionRatePct: 6.5,
      premiumAdFeeKz: 3500,
      featuredHomeFeeKz: 7500,
      proSellerMonthlyFeeKz: 25000,
      businessBannerFeeKz: 45000,
      updatedBy: "admin_uid",
      updatedAt: past(),
    })
  );

  await assertSucceeds(buyerDb.collection("platform_config").doc("monetization").get());
});

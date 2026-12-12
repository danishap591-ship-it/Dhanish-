const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const SHOP_A_UID = "shop_owner_a_123";
const SHOP_B_UID = "shop_owner_b_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validShopProfilePayload(ownerUid, overrides = {}) {
  const ts = new Date(Date.now() - 2000);
  return {
    ownerUid,
    ownerEmail: "owner@example.com",
    businessName: "Kochi Spice Mart",
    tagline: "Quality Goods & Fair Prices",
    address: "MG Road, Kochi",
    phone: "9847012345",
    taxIdLabel: "Tax / GST ID",
    taxIdValue: "32ABCDE1234F1Z5",
    currencySymbol: "₹",
    defaultTaxRate: 5.0,
    invoicePrefix: "INV-",
    nextInvoiceSequence: 101,
    footerNote: "Thank you for supporting our local business!",
    accentTemplate: "EMERALD",
    showTaxBreakdown: true,
    showDigitalPayHint: true,
    digitalPayHandle: "kochispice@upi",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validInvoicePayload(shopId, overrides = {}) {
  const ts = new Date(Date.now() - 2000);
  return {
    shopId,
    invoiceNumber: "INV-0101",
    customerName: "Ananya Nair",
    customerPhone: "9847000001",
    subtotal: 500.0,
    discountAmount: 0.0,
    discountIsPercent: false,
    discountInput: 0.0,
    taxRate: 5.0,
    taxAmount: 25.0,
    totalAmount: 525.0,
    paidAmount: 200.0,
    paymentStatus: "PARTIAL",
    primaryMethod: "CASH",
    notes: "Deliver by evening",
    headerTitle: "INVOICE",
    accentTheme: "EMERALD",
    showBusinessPhone: true,
    showTaxId: true,
    createdAtMillis: Date.now() - 2000,
    dayKey: "2026-12-12",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validStaffPayload(shopId, overrides = {}) {
  const ts = new Date(Date.now() - 2000);
  return {
    shopId,
    name: "Suresh Kumar",
    role: "Sales Helper",
    salaryType: "MONTHLY",
    salaryAmount: 12000.0,
    createdAtMillis: Date.now() - 2000,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any shop data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("shops").get());
  await assertFails(unauthDb.collection("shops").doc(SHOP_A_UID).get());
  await assertFails(
    unauthDb.collection("shops").doc(SHOP_A_UID).set(validShopProfilePayload(SHOP_A_UID))
  );
  await assertFails(
    unauthDb.collection("shops").doc(SHOP_A_UID).collection("invoices").get()
  );
  await assertFails(
    unauthDb.collection("shops").doc(SHOP_A_UID).collection("catalogItems").get()
  );
  await assertFails(
    unauthDb.collection("shops").doc(SHOP_A_UID).collection("staff").get()
  );
});

test("Authenticated user cannot list all shops or access another shop's documents", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("shops").doc(SHOP_B_UID).set(validShopProfilePayload(SHOP_B_UID));
    await db
      .collection("shops")
      .doc(SHOP_B_UID)
      .collection("invoices")
      .doc("inv_b1")
      .set(validInvoicePayload(SHOP_B_UID));
    await db
      .collection("shops")
      .doc(SHOP_B_UID)
      .collection("staff")
      .doc("staff_b1")
      .set(validStaffPayload(SHOP_B_UID));
  });

  const shopADb = testEnv.authenticatedContext(SHOP_A_UID).firestore();
  await assertFails(shopADb.collection("shops").get());
  await assertFails(shopADb.collection("shops").doc(SHOP_B_UID).get());
  await assertFails(
    shopADb
      .collection("shops")
      .doc(SHOP_B_UID)
      .update({ businessName: "Hijacked Shop", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    shopADb.collection("shops").doc(SHOP_B_UID).collection("invoices").get()
  );
  await assertFails(
    shopADb.collection("shops").doc(SHOP_B_UID).collection("invoices").doc("inv_b1").get()
  );
  await assertFails(
    shopADb.collection("shops").doc(SHOP_B_UID).collection("staff").get()
  );
  await assertFails(
    shopADb.collection("shops").doc(SHOP_B_UID).collection("invoices").doc("inv_b1").delete()
  );
});

test("Shop owner can create and update shop profile & catalog items with valid Kotlin-aligned payloads", async () => {
  const shopADb = testEnv.authenticatedContext(SHOP_A_UID).firestore();
  const shopRef = shopADb.collection("shops").doc(SHOP_A_UID);

  await assertSucceeds(shopRef.set(validShopProfilePayload(SHOP_A_UID)));
  await assertSucceeds(shopRef.get());

  // Partial update on shop profile + Shop Access PIN hash
  await assertSucceeds(
    shopRef.update({
      businessName: "Kochi Spice Supermart",
      accessPinHash: "a1b2c3d4e5f6",
      accessPinSalt: "salt1234",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable ownerUid change or tampered future timestamp
  await assertFails(
    shopRef.update({
      ownerUid: SHOP_B_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    shopRef.update({
      businessName: "Future Shop",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Catalog item create & partial update (no @DocumentId `id` field)
  const catRef = shopRef.collection("catalogItems").doc("cat_1");
  const ts = new Date(Date.now() - 2000);
  await assertSucceeds(
    catRef.set({
      shopId: SHOP_A_UID,
      name: "Cardamom Green",
      sku: "CRD-1",
      unitPrice: 420.0,
      unitLabel: "kg",
      category: "Spices",
      stockQty: 15.0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    catRef.update({
      unitPrice: 450.0,
      stockQty: 14.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(shopRef.collection("catalogItems").get());

  // Reject extra @DocumentId `id` key in catalog write
  await assertFails(
    shopRef.collection("catalogItems").doc("cat_2").set({
      id: "cat_2",
      shopId: SHOP_A_UID,
      name: "Bad Item",
      unitPrice: 10.0,
      unitLabel: "pcs",
      category: "General",
      stockQty: 1.0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Atomic invoice creation with items/payments, payment recording, terminal PAID lock, and orphan rejection", async () => {
  const shopADb = testEnv.authenticatedContext(SHOP_A_UID).firestore();
  const shopRef = shopADb.collection("shops").doc(SHOP_A_UID);
  await assertSucceeds(shopRef.set(validShopProfilePayload(SHOP_A_UID)));

  const ts = new Date(Date.now() - 2000);
  const invRef = shopRef.collection("invoices").doc("inv_1");
  const itemRef = shopRef.collection("invoiceItems").doc("item_1");
  const pay1Ref = shopRef.collection("payments").doc("pay_1");

  // Batch create invoice + line item + initial payment (existsAfter parent check)
  const batch = shopADb.batch();
  batch.set(invRef, validInvoicePayload(SHOP_A_UID));
  batch.set(itemRef, {
    shopId: SHOP_A_UID,
    invoiceId: "inv_1",
    name: "Cooking Oil 2L",
    quantity: 1.0,
    unitLabel: "bottle",
    unitPrice: 500.0,
    lineTotal: 500.0,
    createdAt: ts,
  });
  batch.set(pay1Ref, {
    shopId: SHOP_A_UID,
    invoiceId: "inv_1",
    amount: 200.0,
    method: "CASH",
    digitalChannel: "",
    referenceCode: "",
    recordedAtMillis: Date.now() - 2000,
    dayKey: "2026-12-12",
    createdAt: ts,
  });
  await assertSucceeds(batch.commit());

  // Orphaned invoiceItem for nonexistent parent invoice must fail
  await assertFails(
    shopRef.collection("invoiceItems").doc("orphan_item").set({
      shopId: SHOP_A_UID,
      invoiceId: "missing_inv",
      name: "Orphan",
      quantity: 1.0,
      unitLabel: "pcs",
      unitPrice: 50.0,
      lineTotal: 50.0,
      createdAt: ts,
    })
  );

  // Customize layout allowed
  await assertSucceeds(
    invRef.update({
      headerTitle: "CASH RECEIPT",
      accentTheme: "AMBER",
      notes: "Paid at counter",
      showBusinessPhone: false,
      showTaxId: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Record final payment transitioning PARTIAL -> PAID
  const settleBatch = shopADb.batch();
  settleBatch.set(shopRef.collection("payments").doc("pay_2"), {
    shopId: SHOP_A_UID,
    invoiceId: "inv_1",
    amount: 325.0,
    method: "DIGITAL",
    digitalChannel: "UPI",
    referenceCode: "UPI-9988",
    recordedAtMillis: Date.now() - 500,
    dayKey: "2026-12-12",
    createdAt: new Date(Date.now() - 500),
  });
  settleBatch.update(invRef, {
    paidAmount: 525.0,
    paymentStatus: "PAID",
    primaryMethod: "MIXED",
    updatedAt: new Date(Date.now() - 500),
  });
  await assertSucceeds(settleBatch.commit());

  // Terminal PAID lock: further payment mutation on PAID invoice must fail
  await assertFails(
    invRef.update({
      paidAmount: 525.0,
      paymentStatus: "PARTIAL",
      primaryMethod: "CASH",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Staff member & salary payment creation enforce parent existence and UPI/CASH modes", async () => {
  const shopADb = testEnv.authenticatedContext(SHOP_A_UID).firestore();
  const shopRef = shopADb.collection("shops").doc(SHOP_A_UID);
  const ts = new Date(Date.now() - 2000);

  const staffRef = shopRef.collection("staff").doc("staff_1");
  await assertSucceeds(staffRef.set(validStaffPayload(SHOP_A_UID)));

  await assertSucceeds(
    shopRef.collection("staffPayments").doc("sp_1").set({
      shopId: SHOP_A_UID,
      staffId: "staff_1",
      amount: 6000.0,
      paymentMode: "UPI",
      note: "Advance",
      periodKey: "2026-12",
      paidAtMillis: Date.now() - 1000,
      createdAt: ts,
    })
  );

  // Invalid paymentMode or missing parent staff must fail
  await assertFails(
    shopRef.collection("staffPayments").doc("sp_bad_mode").set({
      shopId: SHOP_A_UID,
      staffId: "staff_1",
      amount: 1000.0,
      paymentMode: "CRYPTO",
      periodKey: "2026-12",
      paidAtMillis: Date.now() - 1000,
      createdAt: ts,
    })
  );
  await assertFails(
    shopRef.collection("staffPayments").doc("sp_orphan").set({
      shopId: SHOP_A_UID,
      staffId: "nonexistent_staff",
      amount: 1000.0,
      paymentMode: "CASH",
      periodKey: "2026-12",
      paidAtMillis: Date.now() - 1000,
      createdAt: ts,
    })
  );
});

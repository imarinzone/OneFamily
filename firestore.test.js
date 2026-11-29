const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user: cannot read personal expenses or households", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("personal_expenses").get()
  );
  await assertFails(unauthDb.collection("households").get());
});

test("Personal privacy: Bob cannot read Alice's personal expenses even if in same household", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("personal_expenses")
      .doc("exp_1")
      .set({
        userId: ALICE_UID,
        userName: "Alice",
        title: "Personal Gift",
        amount: 1200,
        type: "EXPENSE",
        category: "Shopping",
        accountName: "HDFC Bank ••4821",
        paymentMode: "UPI",
        visibility: "PERSONAL",
        transactionDateMillis: 1730000000000,
        createdAt: new Date(1730000000000),
        updatedAt: new Date(1730000000000),
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("personal_expenses").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("personal_expenses").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personal_expenses")
      .doc("exp_1")
      .get()
  );
});

test("Household shared expenses: Alice and Bob in same household can query shared expenses, Charlie cannot", async () => {
  const householdId = "house_ab";
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("households").doc(householdId).set({
      name: "Sharma Family",
      ownerUid: ALICE_UID,
      joinCode: "ONEF99",
      memberUids: [ALICE_UID, BOB_UID],
      monthlyBudgetLimit: 75000,
      currencySymbol: "₹",
      createdAt: new Date(1730000000000),
      updatedAt: new Date(1730000000000),
    });
    await db
      .collection("households")
      .doc(householdId)
      .collection("shared_expenses")
      .doc("shared_1")
      .set({
        userId: ALICE_UID,
        userName: "Alice",
        householdId: householdId,
        title: "BigBasket Groceries",
        amount: 2450,
        type: "EXPENSE",
        category: "Groceries",
        accountName: "ICICI Card ••9012",
        paymentMode: "CARD",
        visibility: "SHARED",
        transactionDateMillis: 1730000000000,
        memberUids: [ALICE_UID, BOB_UID],
        createdAt: new Date(1730000000000),
        updatedAt: new Date(1730000000000),
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    bobDb
      .collection("households")
      .doc(householdId)
      .collection("shared_expenses")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Unfiltered list or querying another member's array-contains must fail
  await assertFails(
    charlieDb
      .collection("households")
      .doc(householdId)
      .collection("shared_expenses")
      .get()
  );

  await assertFails(
    charlieDb
      .collection("households")
      .doc(householdId)
      .collection("shared_expenses")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  await assertFails(
    charlieDb
      .collection("households")
      .doc(householdId)
      .collection("shared_expenses")
      .doc("shared_1")
      .get()
  );
});

test("Shadow update test: rejecting unexpected ghost fields on UserProfile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      personalMonthlyBudget: 30000,
      currencySymbol: "₹",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("SMS deduplication signatures: linkedSmsSignatures allowed on create/update and bounded to <= 20 items", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personal_expenses")
      .doc("sms_exp_1")
      .set({
        userId: ALICE_UID,
        userName: "Alice",
        title: "Blue Bottle Cafe",
        amount: 1850,
        type: "EXPENSE",
        category: "Food & Dining",
        accountName: "HDFC Bank ••4821",
        paymentMode: "UPI",
        visibility: "PERSONAL",
        smsSignature: "sms_sig_primary_1",
        linkedSmsSignatures: [],
        transactionDateMillis: 1730000000000,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personal_expenses")
      .doc("sms_exp_1")
      .update({
        linkedSmsSignatures: ["sms_sig_dup_2"],
        updatedAt: new Date(Date.now() - 500),
      })
  );

  const oversizedSignatures = Array.from({ length: 21 }, (_, idx) => `sig_${idx}`);
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personal_expenses")
      .doc("sms_exp_1")
      .update({
        linkedSmsSignatures: oversizedSignatures,
        updatedAt: new Date(Date.now() - 250),
      })
  );
});

test("FinancialAccounts: DEBIT_CARD linked to bank and monthlySpendLimit allowed for owner, negative spend limit and cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("hdfc_debit_5512")
      .set({
        userId: ALICE_UID,
        name: "HDFC Millennia Debit Card ••5512",
        bankName: "HDFC Bank",
        accountType: "DEBIT_CARD",
        lastFourDigits: "5512",
        balance: 84250,
        creditLimit: 0,
        linkedBankAccountId: "hdfc_salary_4321",
        linkedBankAccountName: "HDFC Salary A/c",
        monthlySpendLimit: 15000,
        alertThresholdPercent: 80,
        isSharedVisible: true,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("hdfc_debit_5512")
      .update({
        monthlySpendLimit: 20000,
        alertThresholdPercent: 85,
        spendLimitPeriod: "CUSTOM",
        spendLimitStartMillis: 1730000000000,
        spendLimitEndMillis: 1732500000000,
        billingCycleDay: 15,
        isHidden: true,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("hdfc_debit_5512")
      .update({
        billingCycleDay: 35,
        updatedAt: new Date(Date.now() - 400),
      })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("hdfc_debit_5512")
      .update({
        spendLimitPeriod: "DAILY",
        updatedAt: new Date(Date.now() - 300),
      })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("hdfc_debit_5512")
      .update({
        isHidden: "yes",
        updatedAt: new Date(Date.now() - 280),
      })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("accounts")
      .doc("hdfc_debit_5512")
      .update({
        monthlySpendLimit: -500,
        updatedAt: new Date(Date.now() - 250),
      })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("accounts").get()
  );
});

test("Excluded expenses: isExcludedFromExpense boolean allowed on create/update, non-boolean rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personal_expenses")
      .doc("excluded_exp_1")
      .set({
        userId: ALICE_UID,
        userName: "Alice",
        title: "Self Transfer to Savings",
        amount: 15000,
        type: "EXPENSE",
        category: "Investments",
        accountName: "HDFC Bank ••4821",
        paymentMode: "BANK",
        visibility: "PERSONAL",
        isExcludedFromExpense: true,
        transactionDateMillis: 1730000000000,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personal_expenses")
      .doc("excluded_exp_1")
      .update({
        isExcludedFromExpense: false,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("personal_expenses")
      .doc("excluded_exp_1")
      .update({
        isExcludedFromExpense: "yes",
        updatedAt: new Date(Date.now() - 250),
      })
  );
});

test("Account hard-deletion: sole owner can hard-delete personal data, household, and joinCode; multi-member owner can hand off ownership and remove self, while Bob cannot evict Alice", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // 1. Sole-owner household + personal records
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      personalMonthlyBudget: 25000,
      currencySymbol: "₹",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(ALICE_UID).collection("personal_expenses").doc("p_1").set({
      userId: ALICE_UID,
      userName: "Alice",
      title: "Coffee",
      amount: 250,
      type: "EXPENSE",
      category: "Food & Dining",
      accountName: "HDFC",
      paymentMode: "UPI",
      visibility: "PERSONAL",
      transactionDateMillis: 1730000000000,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("households").doc("sole_hh").set({
      name: "Alice Home",
      ownerUid: ALICE_UID,
      joinCode: "SOLE01",
      memberUids: [ALICE_UID],
      monthlyBudgetLimit: 50000,
      currencySymbol: "₹",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("household_codes").doc("SOLE01").set({
      joinCode: "SOLE01",
      householdId: "sole_hh",
      householdName: "Alice Home",
      ownerUid: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    });

    // 2. Multi-member household owned by Alice with Bob as member
    await db.collection("households").doc("multi_hh").set({
      name: "Shared Home",
      ownerUid: ALICE_UID,
      joinCode: "MULT02",
      memberUids: [ALICE_UID, BOB_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
      memberEmails: { [ALICE_UID]: "alice@test.com", [BOB_UID]: "bob@test.com" },
      monthlyBudgetLimit: 80000,
      currencySymbol: "₹",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("household_codes").doc("MULT02").set({
      joinCode: "MULT02",
      householdId: "multi_hh",
      householdName: "Shared Home",
      ownerUid: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Bob cannot evict Alice or seize ownerUid
  await assertFails(
    bobDb.collection("households").doc("multi_hh").update({
      ownerUid: BOB_UID,
      memberUids: [BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can hand off household_codes ownerUid to Bob and remove herself from multi_hh
  await assertSucceeds(
    aliceDb.collection("household_codes").doc("MULT02").update({
      ownerUid: BOB_UID,
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertSucceeds(
    aliceDb.collection("households").doc("multi_hh").update({
      ownerUid: BOB_UID,
      memberUids: [BOB_UID],
      memberNames: { [BOB_UID]: "Bob" },
      memberEmails: { [BOB_UID]: "bob@test.com" },
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Alice can hard-delete her sole household, join code, personal expenses, and user profile
  await assertSucceeds(aliceDb.collection("household_codes").doc("SOLE01").delete());
  await assertSucceeds(aliceDb.collection("households").doc("sole_hh").delete());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("personal_expenses").doc("p_1").delete()
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).delete());
});

test("Refund spend linking: refundedAmount, linkedRefundIds, and refundOfTransactionId allowed within bounds and rejected when invalid", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const expRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("personal_expenses")
    .doc("orig_spend_1");

  const refundRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("personal_expenses")
    .doc("cashback_1");

  await assertSucceeds(
    expRef.set({
      userId: ALICE_UID,
      userName: "Alice",
      title: "Amazon Shopping",
      amount: 2000,
      type: "EXPENSE",
      category: "Shopping",
      accountName: "HDFC Card ••4821",
      paymentMode: "CARD",
      visibility: "PERSONAL",
      refundedAmount: 0,
      linkedRefundIds: [],
      refundOfTransactionId: "",
      transactionDateMillis: 1730000000000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    refundRef.set({
      userId: ALICE_UID,
      userName: "Alice",
      title: "Amazon Cashback",
      amount: 400,
      type: "INCOME",
      category: "Cashback",
      accountName: "HDFC Card ••4821",
      paymentMode: "CARD",
      visibility: "PERSONAL",
      isExcludedFromExpense: true,
      refundOfTransactionId: "orig_spend_1",
      transactionDateMillis: 1730086400000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    expRef.update({
      refundedAmount: 400,
      linkedRefundIds: ["cashback_1"],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject refundedAmount exceeding original expense amount
  await assertFails(
    expRef.update({
      refundedAmount: 2500,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Reject negative refundedAmount
  await assertFails(
    expRef.update({
      refundedAmount: -50,
      updatedAt: new Date(Date.now() - 200),
    })
  );
});






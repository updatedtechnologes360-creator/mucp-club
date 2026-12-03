const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CLUB_ID = "mucp_main";

const SUPER_ADMIN_UID = "super_admin_uid";
const PRESIDENT_UID = "president_uid";
const FINANCE_UID = "finance_sec_uid";
const MEMBER_UID = "general_member_uid";
const OUTSIDER_UID = "outsider_uid";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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

async function seedClubRolesAndConfig() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = pastDate(10000);
    await db.collection("club_users").doc(SUPER_ADMIN_UID).set({
      uid: SUPER_ADMIN_UID,
      clubId: CLUB_ID,
      displayName: "Mohammad Taleb",
      email: "mohammad.taleb.055@gmail.com",
      role: "SUPER_ADMIN",
      active: true,
      permissions: [
        "viewDashboard",
        "viewFinancials",
        "addIncome",
        "addExpense",
        "approveExpense",
        "editRecords",
        "deleteRecords",
        "manageMembers",
        "viewReports",
        "exportReports",
        "manageUsers",
        "manageSettings",
      ],
      createdAt: now,
      updatedAt: now,
    });

    await db.collection("club_users").doc(PRESIDENT_UID).set({
      uid: PRESIDENT_UID,
      clubId: CLUB_ID,
      displayName: "Club President",
      email: "president@example.com",
      role: "PRESIDENT",
      active: true,
      permissions: [
        "viewDashboard",
        "viewFinancials",
        "addIncome",
        "addExpense",
        "approveExpense",
        "editRecords",
        "manageMembers",
        "viewReports",
        "exportReports",
      ],
      createdAt: now,
      updatedAt: now,
    });

    await db.collection("club_users").doc(FINANCE_UID).set({
      uid: FINANCE_UID,
      clubId: CLUB_ID,
      displayName: "Finance Secretary",
      email: "finance@example.com",
      role: "LOCAL_FINANCE_SECRETARY",
      active: true,
      permissions: [
        "viewDashboard",
        "viewFinancials",
        "addIncome",
        "addExpense",
        "approveExpense",
        "viewReports",
        "exportReports",
      ],
      createdAt: now,
      updatedAt: now,
    });

    await db.collection("club_users").doc(MEMBER_UID).set({
      uid: MEMBER_UID,
      clubId: CLUB_ID,
      displayName: "General Member",
      email: "member@example.com",
      role: "GENERAL_MEMBER",
      active: true,
      permissions: ["viewDashboard"],
      createdAt: now,
      updatedAt: now,
    });

    await db.collection("club_config").doc("main").set({
      clubId: CLUB_ID,
      clubName: "Manikpur United Club & Probashi Sangha",
      shortName: "MUCP",
      currencySymbol: "৳",
      standardRequiredApprovals: 2,
      highValueThreshold: 10000,
      highValueRequiredApprovals: 3,
      requireReceiptForExpense: false,
      monthlyFeeDefault: 500,
      annualFeeDefault: 6000,
      updatedByUid: SUPER_ADMIN_UID,
      updatedAt: now,
    });

    await db.collection("accounts").doc("club_cash").set({
      clubId: CLUB_ID,
      name: "Club Cash",
      accountType: "CLUB_CASH",
      openingBalance: 25000,
      currentBalance: 25000,
      createdByUid: SUPER_ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  await seedClubRolesAndConfig();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("members").where("clubId", "==", CLUB_ID).get());
  await assertFails(unauthDb.collection("expenses").where("clubId", "==", CLUB_ID).get());
  await assertFails(unauthDb.collection("club_config").doc("main").get());
  await assertFails(
    unauthDb.collection("audit_logs").doc("log_1").set({
      clubId: CLUB_ID,
      actorUid: "anon",
      actorName: "Anon",
      actorRole: "GENERAL_MEMBER",
      action: "TEST",
      entityType: "TEST",
      recordId: "1",
      changesSummary: "bad",
      createdAt: pastDate(),
    })
  );
});

test("Bootstrapped email spoofing test: unverified email cannot self-register as SUPER_ADMIN", async () => {
  const spoofedDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: "mohammad.taleb.055@gmail.com",
      email_verified: false,
    })
    .firestore();

  await assertFails(
    spoofedDb.collection("club_users").doc("spoof_uid").set({
      uid: "spoof_uid",
      clubId: CLUB_ID,
      displayName: "Spoofer",
      email: "mohammad.taleb.055@gmail.com",
      role: "SUPER_ADMIN",
      active: true,
      permissions: ["manageUsers"],
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Verified bootstrapped Super Admin can self-register as SUPER_ADMIN; normal user can only register as GENERAL_MEMBER", async () => {
  const adminDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: "mohammad.taleb.055@gmail.com",
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    adminDb.collection("club_users").doc(SUPER_ADMIN_UID).set({
      uid: SUPER_ADMIN_UID,
      clubId: CLUB_ID,
      displayName: "Mohammad Taleb",
      email: "mohammad.taleb.055@gmail.com",
      role: "SUPER_ADMIN",
      active: true,
      permissions: ["viewDashboard", "manageUsers"],
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  const outsiderDb = testEnv
    .authenticatedContext(OUTSIDER_UID, {
      email: "newuser@example.com",
      email_verified: true,
    })
    .firestore();

  // Cannot escalate role on self-registration
  await assertFails(
    outsiderDb.collection("club_users").doc(OUTSIDER_UID).set({
      uid: OUTSIDER_UID,
      clubId: CLUB_ID,
      displayName: "Escalator",
      email: "newuser@example.com",
      role: "PRESIDENT",
      active: true,
      permissions: ["viewDashboard"],
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );

  // Valid GENERAL_MEMBER registration succeeds
  await assertSucceeds(
    outsiderDb.collection("club_users").doc(OUTSIDER_UID).set({
      uid: OUTSIDER_UID,
      clubId: CLUB_ID,
      displayName: "New Member",
      email: "newuser@example.com",
      role: "GENERAL_MEMBER",
      active: true,
      permissions: ["viewDashboard"],
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("PII Isolation: General Member cannot read private member contact or confidential beneficiary PII, while Officers can", async () => {
  await seedClubRolesAndConfig();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = pastDate(10000);
    await db.collection("members").doc("mem_1").set({
      clubId: CLUB_ID,
      memberCode: "MUCP-001",
      fullName: "Rahim Uddin",
      membershipType: "LOCAL",
      status: "ACTIVE",
      village: "Manikpur",
      country: "Bangladesh",
      joiningDate: "2026-01-01",
      createdByUid: SUPER_ADMIN_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("members").doc("mem_1").collection("private").doc("contact").set({
      clubId: CLUB_ID,
      memberId: "mem_1",
      phone: "+8801711000001",
      whatsapp: "+8801711000001",
      address: "Manikpur Bazar",
      updatedAt: now,
    });
    await db.collection("humanitarian_cases").doc("case_1").set({
      clubId: CLUB_ID,
      caseCode: "HUM-001",
      title: "Medical Aid",
      category: "MEDICAL",
      amount: 5000,
      assistanceDate: "2026-12-01",
      description: "Surgery support",
      status: "APPROVED",
      accountId: "club_cash",
      createdByUid: FINANCE_UID,
      createdByName: "Finance Secretary",
      createdAt: now,
      updatedAt: now,
    });
    await db
      .collection("humanitarian_cases")
      .doc("case_1")
      .collection("confidential")
      .doc("beneficiary")
      .set({
        clubId: CLUB_ID,
        caseId: "case_1",
        beneficiaryName: "Confidential Family",
        beneficiaryAddress: "Ward 4, Manikpur",
        contactNumber: "+8801811000002",
        createdByUid: FINANCE_UID,
        updatedAt: now,
      });
  });

  const memberDb = testEnv.authenticatedContext(MEMBER_UID).firestore();
  const financeDb = testEnv.authenticatedContext(FINANCE_UID).firestore();

  // Member can list non-PII club directory with clubId filter, cannot do unfiltered list
  await assertSucceeds(memberDb.collection("members").where("clubId", "==", CLUB_ID).get());
  await assertFails(memberDb.collection("members").get());

  // Member CANNOT read private contact or confidential beneficiary PII
  await assertFails(memberDb.collection("members").doc("mem_1").collection("private").doc("contact").get());
  await assertFails(
    memberDb.collection("humanitarian_cases").doc("case_1").collection("confidential").doc("beneficiary").get()
  );

  // Officer CAN read private contact and confidential beneficiary PII
  await assertSucceeds(financeDb.collection("members").doc("mem_1").collection("private").doc("contact").get());
  await assertSucceeds(
    financeDb.collection("humanitarian_cases").doc("case_1").collection("confidential").doc("beneficiary").get()
  );
});

test("Financial approval rules: President alone cannot bypass multi-approval rules or approve twice", async () => {
  await seedClubRolesAndConfig();
  const financeDb = testEnv
    .authenticatedContext(FINANCE_UID, {
      email: "finance@example.com",
      email_verified: true,
    })
    .firestore();
  const presidentDb = testEnv
    .authenticatedContext(PRESIDENT_UID, {
      email: "president@example.com",
      email_verified: true,
    })
    .firestore();
  const memberDb = testEnv
    .authenticatedContext(MEMBER_UID, {
      email: "member@example.com",
      email_verified: true,
    })
    .firestore();
  const now = pastDate(5000);

  // President cannot submit an expense bypassing standardRequiredApprovals (2)
  await assertFails(
    presidentDb.collection("expenses").doc("exp_bypass").set({
      clubId: CLUB_ID,
      expenseCode: "EXP-001",
      title: "Bypass Attempt",
      category: "OTHER",
      amount: 3000,
      expenseDate: "2026-12-01",
      description: "Trying 1 approval",
      submittedByUid: PRESIDENT_UID,
      submittedByName: "Club President",
      paymentMethod: "CASH",
      accountId: "club_cash",
      status: "PENDING",
      requiredApprovals: 1,
      approverUids: [],
      approvalHistory: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid expense created by Finance Secretary with requiredApprovals = 2
  await assertSucceeds(
    financeDb.collection("expenses").doc("exp_valid").set({
      clubId: CLUB_ID,
      expenseCode: "EXP-002",
      title: "Club Electricity Bill",
      category: "ELECTRICITY",
      amount: 3500,
      expenseDate: "2026-12-01",
      description: "November electricity bill",
      submittedByUid: FINANCE_UID,
      submittedByName: "Finance Secretary",
      paymentMethod: "CASH",
      accountId: "club_cash",
      status: "PENDING",
      requiredApprovals: 2,
      approverUids: [],
      approvalHistory: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // General member without viewFinancials cannot list club expenses
  await assertFails(memberDb.collection("expenses").where("clubId", "==", CLUB_ID).get());

  // President CANNOT mark status = APPROVED on first approval when requiredApprovals == 2
  await assertFails(
    presidentDb.collection("expenses").doc("exp_valid").update({
      approverUids: [PRESIDENT_UID],
      approvedByNames: "Club President",
      approvalHistory: ["APPROVED by Club President (PRESIDENT)"],
      status: "APPROVED",
      updatedAt: pastDate(1000),
    })
  );

  // President's first approval transitions to PARTIALLY_APPROVED
  await assertSucceeds(
    presidentDb.collection("expenses").doc("exp_valid").update({
      approverUids: [PRESIDENT_UID],
      approvedByNames: "Club President",
      approvalHistory: ["APPROVED by Club President (PRESIDENT)"],
      status: "PARTIALLY_APPROVED",
      updatedAt: pastDate(1000),
    })
  );

  // President CANNOT approve the same expense a second time
  await assertFails(
    presidentDb.collection("expenses").doc("exp_valid").update({
      approverUids: [PRESIDENT_UID, "fake_second"],
      approvedByNames: "Club President, Fake",
      approvalHistory: [
        "APPROVED by Club President (PRESIDENT)",
        "APPROVED by Fake",
      ],
      status: "APPROVED",
      updatedAt: pastDate(500),
    })
  );

  // Second officer (Finance Secretary) completes the 2nd approval -> APPROVED
  await assertSucceeds(
    financeDb.collection("expenses").doc("exp_valid").update({
      approverUids: [PRESIDENT_UID, FINANCE_UID],
      approvedByNames: "Club President, Finance Secretary",
      approvalHistory: [
        "APPROVED by Club President (PRESIDENT)",
        "APPROVED by Finance Secretary (LOCAL_FINANCE_SECRETARY)",
      ],
      status: "APPROVED",
      updatedAt: pastDate(500),
    })
  );

  // Terminal state locking: cannot modify or delete an APPROVED expense
  await assertFails(
    presidentDb.collection("expenses").doc("exp_valid").update({
      title: "Tampered Title",
      updatedAt: pastDate(100),
    })
  );
  await assertFails(presidentDb.collection("expenses").doc("exp_valid").delete());
});

test("Audit logs are append-only: cannot be updated or deleted even by Super Admin", async () => {
  await seedClubRolesAndConfig();
  const adminDb = testEnv
    .authenticatedContext(SUPER_ADMIN_UID, {
      email: "mohammad.taleb.055@gmail.com",
      email_verified: true,
    })
    .firestore();

  await assertSucceeds(
    adminDb.collection("audit_logs").doc("log_1").set({
      clubId: CLUB_ID,
      actorUid: SUPER_ADMIN_UID,
      actorName: "Mohammad Taleb",
      actorRole: "SUPER_ADMIN",
      action: "CREATE_EXPENSE",
      entityType: "EXPENSE",
      recordId: "exp_valid",
      changesSummary: "Submitted EXP-002 for 3500",
      createdAt: pastDate(1000),
    })
  );

  await assertFails(
    adminDb.collection("audit_logs").doc("log_1").update({
      changesSummary: "Tampered log",
    })
  );
  await assertFails(adminDb.collection("audit_logs").doc("log_1").delete());
});

test("Contributions, Donations, Account Transfers, and Meetings enforce permission & schema parity", async () => {
  await seedClubRolesAndConfig();
  const financeDb = testEnv
    .authenticatedContext(FINANCE_UID, {
      email: "finance@example.com",
      email_verified: true,
    })
    .firestore();
  const memberDb = testEnv
    .authenticatedContext(MEMBER_UID, {
      email: "member@example.com",
      email_verified: true,
    })
    .firestore();
  const now = pastDate(5000);

  // Finance Secretary can record a contribution and a donation
  await assertSucceeds(
    financeDb.collection("contributions").doc("contrib_1").set({
      clubId: CLUB_ID,
      memberId: "mem_1",
      memberName: "Rahim Uddin",
      memberCode: "MUCP-001",
      contributionType: "MONTHLY",
      periodKey: "2026-12",
      amount: 500,
      paymentDate: "2026-12-01",
      paymentMethod: "CASH",
      accountId: "club_cash",
      receiptNumber: "CON-202612-001",
      createdByUid: FINANCE_UID,
      createdByName: "Finance Secretary",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    financeDb.collection("donations").doc("don_1").set({
      clubId: CLUB_ID,
      donorName: "Haji Karim",
      amount: 10000,
      donationDate: "2026-12-01",
      purpose: "Winter blanket distribution",
      category: "HUMANITARIAN",
      paymentMethod: "BANK_TRANSFER",
      accountId: "club_cash",
      receiptNumber: "DON-202612-001",
      createdByUid: FINANCE_UID,
      createdByName: "Finance Secretary",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Same-account transfer must fail
  await assertFails(
    financeDb.collection("account_transfers").doc("tr_bad").set({
      clubId: CLUB_ID,
      fromAccountId: "club_cash",
      fromAccountName: "Club Cash",
      toAccountId: "club_cash",
      toAccountName: "Club Cash",
      amount: 1000,
      transferDate: "2026-12-01",
      createdByUid: FINANCE_UID,
      createdByName: "Finance Secretary",
      createdAt: now,
    })
  );

  // Valid transfer succeeds
  await assertSucceeds(
    financeDb.collection("account_transfers").doc("tr_good").set({
      clubId: CLUB_ID,
      fromAccountId: "club_cash",
      fromAccountName: "Club Cash",
      toAccountId: "bank_main",
      toAccountName: "Bank Account",
      amount: 5000,
      transferDate: "2026-12-01",
      referenceNo: "TRF-001",
      createdByUid: FINANCE_UID,
      createdByName: "Finance Secretary",
      createdAt: now,
    })
  );

  // General Member cannot create meetings, Finance Secretary can, and General Member can list meetings
  await assertFails(
    memberDb.collection("meetings").doc("meet_1").set({
      clubId: CLUB_ID,
      title: "Unauthorized Meeting",
      meetingDate: "2026-12-10",
      meetingTime: "19:00",
      location: "Club Hall",
      agenda: "Test",
      attendeeNames: [],
      attendeeCount: 0,
      createdByUid: MEMBER_UID,
      createdByName: "General Member",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    financeDb.collection("meetings").doc("meet_1").set({
      clubId: CLUB_ID,
      title: "Monthly Executive Meeting",
      meetingDate: "2026-12-10",
      meetingTime: "19:00",
      location: "Manikpur Club Hall",
      agenda: "Review winter humanitarian support",
      attendeeNames: ["Mohammad Taleb", "Finance Secretary"],
      attendeeCount: 2,
      createdByUid: FINANCE_UID,
      createdByName: "Finance Secretary",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(memberDb.collection("meetings").where("clubId", "==", CLUB_ID).get());
});

test("Extended member profile fields (bloodGroup, photoAttachmentId, designation, emergencyContact, dateOfBirth) obey rules", async () => {
  await seedClubRolesAndConfig();
  const presidentDb = testEnv
    .authenticatedContext(PRESIDENT_UID, {
      email: "president@example.com",
      email_verified: true,
    })
    .firestore();
  const memberDb = testEnv
    .authenticatedContext(MEMBER_UID, {
      email: "member@example.com",
      email_verified: true,
    })
    .firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    presidentDb.collection("members").doc("mem_ext").set({
      clubId: CLUB_ID,
      memberCode: "MUCP-010",
      fullName: "Kamal Uddin",
      membershipType: "EXPATRIATE",
      status: "ACTIVE",
      village: "মানিকপুর",
      country: "সৌদি আরব",
      bloodGroup: "O+",
      clubDesignation: "সাংগঠনিক সম্পাদক",
      occupation: "ব্যবসা",
      fatherOrSpouseName: "হাজী করিম উদ্দিন",
      photoAttachmentId: "att_photo_1",
      joiningDate: "2026-01-15",
      createdByUid: PRESIDENT_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    presidentDb.collection("members").doc("mem_ext").collection("private").doc("contact").set({
      clubId: CLUB_ID,
      memberId: "mem_ext",
      phone: "+8801711999999",
      whatsapp: "+8801711999999",
      emergencyContact: "+8801811888888",
      dateOfBirth: "1992-05-10",
      address: "মানিকপুর বাজার",
      updatedAt: now,
    })
  );

  // General member cannot create/edit members or read private contact
  await assertFails(
    memberDb.collection("members").doc("mem_ext").update({
      bloodGroup: "A+",
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    memberDb.collection("members").doc("mem_ext").collection("private").doc("contact").get()
  );
});

test("Member self-registration on sign-in succeeds for own deterministic member doc and rejects hijacking or role escalation", async () => {
  await seedClubRolesAndConfig();
  const memberDb = testEnv
    .authenticatedContext(MEMBER_UID, {
      email: "member@example.com",
      email_verified: true,
    })
    .firestore();
  const now = pastDate(4000);
  const selfMemberId = `mem_${MEMBER_UID}`;

  // Cannot create a member under someone else's ID or assign President designation
  await assertFails(
    memberDb.collection("members").doc("mem_other").set({
      clubId: CLUB_ID,
      memberCode: "MUCP-099",
      fullName: "Spoofed Member",
      membershipType: "LOCAL",
      status: "ACTIVE",
      village: "মানিকপুর",
      country: "বাংলাদেশ",
      joiningDate: "2026-12-03",
      clubDesignation: "সাধারণ সদস্য",
      linkedUserUid: MEMBER_UID,
      createdByUid: MEMBER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    memberDb.collection("members").doc(selfMemberId).set({
      clubId: CLUB_ID,
      memberCode: "MUCP-099",
      fullName: "Self Escalator",
      membershipType: "LOCAL",
      status: "ACTIVE",
      village: "মানিকপুর",
      country: "বাংলাদেশ",
      joiningDate: "2026-12-03",
      clubDesignation: "সভাপতি",
      linkedUserUid: MEMBER_UID,
      createdByUid: MEMBER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid self-registration creates members/mem_<uid>, private/contact, and links club_users/<uid>.linkedMemberId
  await assertSucceeds(
    memberDb.collection("members").doc(selfMemberId).set({
      clubId: CLUB_ID,
      memberCode: "MUCP-050",
      fullName: "Rahim Member",
      membershipType: "LOCAL",
      status: "ACTIVE",
      village: "মানিকপুর",
      country: "বাংলাদেশ",
      bloodGroup: "B+",
      clubDesignation: "সাধারণ সদস্য",
      occupation: "ব্যবসা",
      fatherOrSpouseName: "আব্দুল করিম",
      joiningDate: "2026-12-03",
      linkedUserUid: MEMBER_UID,
      createdByUid: MEMBER_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    memberDb.collection("members").doc(selfMemberId).collection("private").doc("contact").set({
      clubId: CLUB_ID,
      memberId: selfMemberId,
      phone: "+8801711223344",
      whatsapp: "+8801711223344",
      emergencyContact: "+8801811223344",
      dateOfBirth: "1995-03-20",
      address: "মানিকপুর",
      notes: "",
      linkedUserUid: MEMBER_UID,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    memberDb.collection("club_users").doc(MEMBER_UID).update({
      displayName: "Rahim Member",
      linkedMemberId: selfMemberId,
      updatedAt: pastDate(1000),
    })
  );

  // Member can read their own private contact and update their own bloodGroup/occupation
  await assertSucceeds(
    memberDb.collection("members").doc(selfMemberId).collection("private").doc("contact").get()
  );
  await assertSucceeds(
    memberDb.collection("members").doc(selfMemberId).update({
      bloodGroup: "O+",
      occupation: "চাকরি",
      updatedAt: pastDate(500),
    })
  );

  // Member cannot alter status or memberCode on self-update
  await assertFails(
    memberDb.collection("members").doc(selfMemberId).update({
      memberCode: "MUCP-001",
      updatedAt: pastDate(200),
    })
  );
});

test("Admin can edit accounts, donations, income, and edit/delete monthly contributions while general member cannot", async () => {
  await seedClubRolesAndConfig();
  const presidentDb = testEnv
    .authenticatedContext(PRESIDENT_UID, {
      email: "president@example.com",
      email_verified: true,
    })
    .firestore();
  const financeDb = testEnv
    .authenticatedContext(FINANCE_UID, {
      email: "finance@example.com",
      email_verified: true,
    })
    .firestore();
  const memberDb = testEnv
    .authenticatedContext(MEMBER_UID, {
      email: "member@example.com",
      email_verified: true,
    })
    .firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    financeDb.collection("contributions").doc("con_edit_1").set({
      clubId: CLUB_ID,
      memberId: "mem_1",
      memberName: "Rahim Uddin",
      memberCode: "MUCP-001",
      contributionType: "MONTHLY",
      periodKey: "2026-12",
      amount: 500,
      paymentDate: "2026-12-01",
      paymentMethod: "CASH",
      accountId: "club_cash",
      receiptNumber: "CON-202612-010",
      createdByUid: FINANCE_UID,
      createdByName: "Finance Secretary",
      createdAt: now,
      updatedAt: now,
    })
  );

  // General member cannot edit or delete contributions or edit club accounts
  await assertFails(
    memberDb.collection("contributions").doc("con_edit_1").update({
      amount: 1000,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(memberDb.collection("contributions").doc("con_edit_1").delete());
  await assertFails(
    memberDb.collection("accounts").doc("club_cash").update({
      name: "Hacked Cash",
      updatedAt: pastDate(1000),
    })
  );

  // Admin (President) can edit contribution, edit club account, and delete contribution
  await assertSucceeds(
    presidentDb.collection("contributions").doc("con_edit_1").update({
      amount: 700,
      periodKey: "2026-11",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    presidentDb.collection("accounts").doc("club_cash").update({
      name: "Manikpur Main Cash",
      currentBalance: 25700,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(presidentDb.collection("contributions").doc("con_edit_1").delete());
});



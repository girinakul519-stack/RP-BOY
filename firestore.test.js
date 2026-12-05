const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_nakul_uid";
const OTHER_UID = "stranger_uid";
const BOOTSTRAP_UID = "bootstrap_uid";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated user cannot read or write employees", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("offices").doc(ADMIN_UID).collection("employees").get());
  await assertFails(
    unauthDb.collection("offices").doc(ADMIN_UID).collection("employees").doc("emp1").set({
      adminUid: ADMIN_UID,
      employeeId: "RP-1001",
      fullName: "Rahul Das",
      mobileNumber: "9876543210",
      workingArea: "Zone A",
      routeColorHex: "#D91E2A",
      passwordHash: "a".repeat(64),
      passwordSalt: "salt12345",
      status: "PENDING_ACTIVATION",
      onDuty: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation: another authenticated user cannot read or write office data", async () => {
  const otherDb = testEnv.authenticatedContext(OTHER_UID, {
    email: "other@example.com",
    email_verified: true,
  }).firestore();

  await assertFails(otherDb.collection("offices").doc(ADMIN_UID).collection("employees").get());
  await assertFails(otherDb.collection("offices").doc(ADMIN_UID).collection("notifications").get());
  await assertFails(
    otherDb.collection("offices").doc(ADMIN_UID).collection("employees").doc("emp1").set({
      adminUid: ADMIN_UID,
      employeeId: "RP-1001",
      fullName: "Rahul Das",
      mobileNumber: "9876543210",
      workingArea: "Zone A",
      routeColorHex: "#D91E2A",
      passwordHash: "a".repeat(64),
      passwordSalt: "salt12345",
      status: "PENDING_ACTIVATION",
      onDuty: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Email spoofing: unverified girinakul519@gmail.com cannot access another admin office", async () => {
  const spoofDb = testEnv.authenticatedContext(OTHER_UID, {
    email: "girinakul519@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(spoofDb.collection("offices").doc(ADMIN_UID).collection("employees").get());
});

test("Verified bootstrapped admin email can read office data", async () => {
  const adminDb = testEnv.authenticatedContext(BOOTSTRAP_UID, {
    email: "girinakul519@gmail.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(adminDb.collection("offices").doc(ADMIN_UID).collection("employees").get());
});

test("Admin can create, auto-activate, update status, and reject ghost/tampered fields on employees", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const empRef = adminDb.collection("offices").doc(ADMIN_UID).collection("employees").doc("emp_1001");
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    empRef.set({
      adminUid: ADMIN_UID,
      employeeId: "RP-1001",
      fullName: "Arjun Mondal",
      mobileNumber: "9876543210",
      workingArea: "Durgapur Market",
      routeColorHex: "#D91E2A",
      passwordHash: "b".repeat(64),
      passwordSalt: "salt_abc123",
      status: "PENDING_ACTIVATION",
      onDuty: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Auto-activation partial update
  await assertSucceeds(
    empRef.update({
      status: "ACTIVE",
      profileSelfieBase64: "/9j/4AAQSkZJRgABAQAAAQABAAD/",
      activatedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field
  await assertFails(
    adminDb.collection("offices").doc(ADMIN_UID).collection("employees").doc("emp_ghost").set({
      adminUid: ADMIN_UID,
      employeeId: "RP-1002",
      fullName: "Ghost User",
      mobileNumber: "9876543210",
      workingArea: "Zone B",
      routeColorHex: "#1565C0",
      passwordHash: "c".repeat(64),
      passwordSalt: "salt_xyz123",
      status: "ACTIVE",
      onDuty: false,
      isAdminOverride: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject future timestamp
  await assertFails(
    empRef.update({
      status: "SUSPENDED",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Attendance lifecycle: start duty, complete duty, and terminal state lock", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const attRef = adminDb.collection("offices").doc(ADMIN_UID).collection("attendance").doc("att_1");
  const now = new Date(Date.now() - 10000);

  await assertSucceeds(
    attRef.set({
      adminUid: ADMIN_UID,
      employeeDocId: "emp_1001",
      employeeId: "RP-1001",
      employeeName: "Arjun Mondal",
      dateKey: "2026-12-05",
      status: "ON_DUTY",
      startTime: now,
      startLat: 23.5204,
      startLng: 87.3119,
      startAddress: "City Centre, Durgapur",
      startSelfieBase64: "base64data",
      totalWorkingMinutes: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    attRef.update({
      status: "COMPLETED",
      endTime: new Date(Date.now() - 1000),
      endLat: 23.525,
      endLng: 87.315,
      endAddress: "Benachity, Durgapur",
      endSelfieBase64: "base64end",
      totalWorkingMinutes: 480,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: COMPLETED record cannot be modified again
  await assertFails(
    attRef.update({
      totalWorkingMinutes: 999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Route points, Long Stay Alerts, Notifications, and Settings obey schema and ownership", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    adminDb.collection("offices").doc(ADMIN_UID).collection("route_points").doc("pt_1").set({
      adminUid: ADMIN_UID,
      employeeDocId: "emp_1001",
      employeeId: "RP-1001",
      employeeName: "Arjun Mondal",
      routeColorHex: "#D91E2A",
      dateKey: "2026-12-05",
      latitude: 23.5204,
      longitude: 87.3119,
      accuracyMeters: 8.5,
      address: "City Centre",
      recordedAt: now,
      createdAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("offices").doc(ADMIN_UID).collection("long_stay_alerts").doc("ls_1").set({
      adminUid: ADMIN_UID,
      employeeDocId: "emp_1001",
      employeeId: "RP-1001",
      employeeName: "Arjun Mondal",
      dateKey: "2026-12-05",
      latitude: 23.5204,
      longitude: 87.3119,
      address: "City Centre Market",
      stayDurationMinutes: 6,
      acknowledged: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("offices").doc(ADMIN_UID).collection("notifications").doc("n_1").set({
      adminUid: ADMIN_UID,
      type: "LONG_STAY_ALERT",
      title: "Long Stay Alert: RP-1001",
      message: "Arjun Mondal stayed 6 min at City Centre Market",
      employeeId: "RP-1001",
      employeeName: "Arjun Mondal",
      address: "City Centre Market",
      stayDurationMinutes: 6,
      read: false,
      createdAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("offices").doc(ADMIN_UID).collection("settings").doc("long_stay").set({
      adminUid: ADMIN_UID,
      stayThresholdMinutes: 5,
      radiusMeters: 100,
      audibleAlarmEnabled: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

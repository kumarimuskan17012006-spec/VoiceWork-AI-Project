const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_worker_123";
const BOB_UID = "bob_employer_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, overrides = {}) {
  const pastTime = new Date(Date.now() - 5000);
  return {
    userId: uid,
    role: "worker",
    languageCode: "bho",
    fullName: "रमेश कुमार",
    village: "छपरा, बिहार",
    phoneNumber: "9876543210",
    skills: "बिजली मिस्त्री, प्लंबर",
    availability: "तुरंत काम खातिर तैयार",
    createdAt: pastTime,
    updatedAt: pastTime,
    ...overrides,
  };
}

function validJobPayload(uid, overrides = {}) {
  const pastTime = new Date(Date.now() - 5000);
  return {
    userId: uid,
    title: "बिजली मिस्त्री / Electrician",
    employerName: "सुरेश ठेकेदार",
    village: "छपरा, बिहार",
    dailyWage: "₹700/दिन",
    contactPhone: "9811223344",
    description: "घर के वायरिंग आ पंखा लगावे के काम",
    languageCode: "bho",
    createdAt: pastTime,
    updatedAt: pastTime,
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

test("Unauthenticated user cannot read or write profiles or jobs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("profiles").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("profiles")
      .doc("profile_1")
      .set(validProfilePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(BOB_UID).collection("jobs").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(BOB_UID)
      .collection("jobs")
      .doc("job_1")
      .set(validJobPayload(BOB_UID))
  );
});

test("Authenticated owner can create, list, update, and delete own voice profile (Bhojpuri/Hindi/English)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profileRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("profiles")
    .doc("profile_1");

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("profiles").get()
  );
  await assertSucceeds(profileRef.get());
  await assertSucceeds(
    profileRef.update({
      skills: "Electrician, Solar Technician",
      languageCode: "en",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(profileRef.delete());
});

test("Authenticated employer can create, list, update, and delete own job listings", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const jobRef = bobDb
    .collection("users")
    .doc(BOB_UID)
    .collection("jobs")
    .doc("job_1");

  await assertSucceeds(jobRef.set(validJobPayload(BOB_UID)));
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("jobs").get()
  );
  await assertSucceeds(
    jobRef.update({
      dailyWage: "₹800/दिन",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(jobRef.delete());
});

test("Cross-user access to PII profiles and jobs is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("profiles")
      .doc("bob_profile")
      .set(validProfilePayload(BOB_UID, { role: "employer" }));
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("jobs")
      .doc("bob_job")
      .set(validJobPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("profiles")
      .doc("bob_profile")
      .get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("jobs").doc("bob_job").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("jobs")
      .doc("bob_job")
      .delete()
  );
});

test("Shadow fields, @DocumentId key, invalid role, future timestamps, and immutable mutations are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const profilesCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("profiles");
  const jobsCol = aliceDb.collection("users").doc(ALICE_UID).collection("jobs");

  await assertFails(
    profilesCol
      .doc("shadow_1")
      .set(validProfilePayload(ALICE_UID, { isVerified: true }))
  );
  await assertFails(
    profilesCol
      .doc("with_id_1")
      .set(validProfilePayload(ALICE_UID, { id: "with_id_1" }))
  );
  await assertFails(
    profilesCol
      .doc("bad_role")
      .set(validProfilePayload(ALICE_UID, { role: "admin" }))
  );
  await assertFails(
    profilesCol
      .doc("future_ts")
      .set(
        validProfilePayload(ALICE_UID, {
          createdAt: new Date(Date.now() + 60000),
        })
      )
  );
  await assertFails(
    jobsCol
      .doc("shadow_job")
      .set(validJobPayload(ALICE_UID, { promoted: true }))
  );
  await assertFails(
    jobsCol
      .doc("spoof_job")
      .set(validJobPayload(BOB_UID))
  );
});

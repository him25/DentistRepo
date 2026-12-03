const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_dentist";
const BOB_UID = "bob_dentist";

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

function validPatientPayload(uid, now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    fullName: "Sara Lin",
    phone: "555-0192",
    email: "sara@example.com",
    age: 32,
    gender: "Female",
    allergies: "Penicillin",
    medicalNotes: "Sensitive molar",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated user cannot read or write any clinic data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("patients").get());
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("patients")
      .doc("p_1")
      .set(validPatientPayload(ALICE_UID))
  );
});

test("Cross-user isolation blocks Bob from reading or writing Alice's clinic records", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("patients")
      .doc("p_1")
      .set(validPatientPayload(ALICE_UID))
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("patients").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("patients").doc("p_1").get());
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("patients")
      .doc("p_1")
      .update({ fullName: "Hijacked", updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("patients").doc("p_1").delete());
});

test("Owner can run full end-to-end patient, appointment, prescription, and payment lifecycle", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const base = aliceDb.collection("users").doc(ALICE_UID);
  const created = new Date(Date.now() - 5000);

  // 1. Create patient (NO @DocumentId `id` key)
  await assertSucceeds(base.collection("patients").doc("p_1").set(validPatientPayload(ALICE_UID, created)));

  // Reject ghost field / @DocumentId `id` field
  await assertFails(
    base.collection("patients").doc("p_2").set({
      ...validPatientPayload(ALICE_UID, created),
      id: "p_2",
    })
  );

  // 2. Create appointment referencing existing patient
  await assertSucceeds(
    base.collection("appointments").doc("a_1").set({
      userId: ALICE_UID,
      patientId: "p_1",
      patientName: "Sara Lin",
      dateIso: "2026-12-02",
      timeSlot: "10:00 AM",
      durationMinutes: 45,
      treatmentType: "Composite Filling",
      toothNumbers: "",
      clinicalNotes: "",
      status: "SCHEDULED",
      estimatedFee: 140.0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject orphan appointment for non-existent patient
  await assertFails(
    base.collection("appointments").doc("a_orphan").set({
      userId: ALICE_UID,
      patientId: "missing_patient",
      patientName: "Ghost",
      dateIso: "2026-12-02",
      timeSlot: "11:00 AM",
      durationMinutes: 30,
      treatmentType: "Checkup",
      toothNumbers: "",
      clinicalNotes: "",
      status: "SCHEDULED",
      estimatedFee: 50.0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Advance stage + save clinical chart
  await assertSucceeds(
    base.collection("appointments").doc("a_1").update({
      status: "IN_CHAIR",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    base.collection("appointments").doc("a_1").update({
      treatmentType: "Composite Filling",
      toothNumbers: "#36",
      clinicalNotes: "Resin restoration completed",
      estimatedFee: 140.0,
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  await assertSucceeds(
    base.collection("appointments").doc("a_1").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock prevents editing completed appointment
  await assertFails(
    base.collection("appointments").doc("a_1").update({
      status: "SCHEDULED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 3. Issue Prescription linked to appointment & patient
  await assertSucceeds(
    base.collection("prescriptions").doc("rx_1").set({
      userId: ALICE_UID,
      patientId: "p_1",
      appointmentId: "a_1",
      rxCode: "RX-1042",
      diagnosis: "Caries #36",
      medications: [
        {
          name: "Ibuprofen",
          dosage: "400 mg",
          frequency: "Every 8 hrs",
          duration: "3 days",
          instructions: "After meals",
        },
      ],
      doctorNotes: "Warm saline rinse",
      issuedAt: created,
    })
  );

  // Prescriptions cannot be altered after issuance
  await assertFails(
    base.collection("prescriptions").doc("rx_1").update({ diagnosis: "Tampered" })
  );

  // 4. Record partial payment then settle balance
  await assertSucceeds(
    base.collection("payments").doc("pay_1").set({
      userId: ALICE_UID,
      patientId: "p_1",
      appointmentId: "a_1",
      invoiceNumber: "INV-10001",
      treatmentDescription: "Composite Filling #36",
      totalAmount: 140.0,
      discountAmount: 20.0,
      paidAmount: 70.0,
      paymentMethod: "CARD",
      paymentStatus: "PARTIAL",
      notes: "Deposit",
      createdAt: created,
      paidAt: created,
    })
  );

  await assertSucceeds(
    base.collection("payments").doc("pay_1").update({
      paidAmount: 120.0,
      paymentMethod: "CASH",
      paymentStatus: "PAID",
      paidAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock prevents modifying PAID invoice
  await assertFails(
    base.collection("payments").doc("pay_1").update({
      paidAmount: 0.0,
      paymentMethod: "CASH",
      paymentStatus: "PENDING",
      paidAt: new Date(Date.now() - 500),
    })
  );

  // Queries aligned with Kotlin repositories succeed
  await assertSucceeds(base.collection("patients").get());
  await assertSucceeds(base.collection("appointments").where("patientId", "==", "p_1").get());
  await assertSucceeds(base.collection("prescriptions").where("appointmentId", "==", "a_1").get());
  await assertSucceeds(base.collection("payments").where("patientId", "==", "p_1").get());
});

const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_school_a";
const STAFF_UID = "staff_school_a";
const OTHER_SCHOOL_OWNER_UID = "owner_school_b";
const STUDENT_1_UID = "student_1";
const STUDENT_2_UID = "student_2";

const SCHOOL_A_ID = "school_a_001";
const SCHOOL_A_CODE = "ESC-8492";
const SCHOOL_A_CODE_NEW = "ESC-9911";
const SCHOOL_A_PANEL = "PNL-8K3M-9Q2P";
const SCHOOL_A_PANEL_NEW = "PNL-4T7R-2W8N";

const SCHOOL_B_ID = "school_b_002";
const SCHOOL_B_CODE = "ESC-3310";
const SCHOOL_B_PANEL = "PNL-7A2B-5C9D";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

async function seedSchoolA() {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const now = pastDate(5000);
  const batch = ownerDb.batch();

  batch.set(ownerDb.collection("schools").doc(SCHOOL_A_ID), {
    name: "Escola Estadual Horizonte",
    city: "Campinas",
    state: "SP",
    accessCode: SCHOOL_A_CODE,
    panelCode: SCHOOL_A_PANEL,
    ownerUid: OWNER_UID,
    createdAt: now,
    updatedAt: now,
  });

  batch.set(
    ownerDb
      .collection("schools")
      .doc(SCHOOL_A_ID)
      .collection("admins")
      .doc(OWNER_UID),
    {
      uid: OWNER_UID,
      schoolId: SCHOOL_A_ID,
      schoolName: "Escola Estadual Horizonte",
      city: "Campinas",
      state: "SP",
      role: "owner",
      panelCode: SCHOOL_A_PANEL,
      joinedAt: now,
    }
  );

  batch.set(
    ownerDb
      .collection("users")
      .doc(OWNER_UID)
      .collection("adminSchools")
      .doc(SCHOOL_A_ID),
    {
      uid: OWNER_UID,
      schoolId: SCHOOL_A_ID,
      schoolName: "Escola Estadual Horizonte",
      city: "Campinas",
      state: "SP",
      role: "owner",
      joinedAt: now,
    }
  );

  batch.set(ownerDb.collection("schoolCodes").doc(SCHOOL_A_CODE), {
    schoolId: SCHOOL_A_ID,
    schoolName: "Escola Estadual Horizonte",
    createdAt: now,
  });

  batch.set(ownerDb.collection("schoolPanelCodes").doc(SCHOOL_A_PANEL), {
    schoolId: SCHOOL_A_ID,
    schoolName: "Escola Estadual Horizonte",
    ownerUid: OWNER_UID,
    createdAt: now,
  });

  await batch.commit();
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

test("Unauthenticated users cannot read or write any collection", async () => {
  await seedSchoolA();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertFails(unauthDb.collection("schoolCodes").doc(SCHOOL_A_CODE).get());
  await assertFails(unauthDb.collection("schoolPanelCodes").doc(SCHOOL_A_PANEL).get());
  await assertFails(unauthDb.collection("schools").doc(SCHOOL_A_ID).get());
  await assertFails(
    unauthDb
      .collection("schools")
      .doc(SCHOOL_A_ID)
      .collection("reports")
      .doc("rep_1")
      .get()
  );
  await assertFails(unauthDb.collectionGroup("reports").get());
});

test("School creation batch succeeds and blocks list enumeration & code hijacking", async () => {
  await assertSucceeds(seedSchoolA());

  const studentDb = testEnv.authenticatedContext(STUDENT_1_UID).firestore();
  const now = pastDate(1000);

  await assertFails(studentDb.collection("schools").get());
  await assertFails(studentDb.collection("schoolCodes").get());
  await assertFails(studentDb.collection("schoolPanelCodes").get());

  await assertSucceeds(studentDb.collection("schoolCodes").doc(SCHOOL_A_CODE).get());

  await assertFails(studentDb.collection("schools").doc(SCHOOL_A_ID).get());
  await assertFails(
    studentDb.collection("schoolCodes").doc(SCHOOL_A_CODE).set({
      schoolId: "fake_school",
      schoolName: "Fake School",
      createdAt: now,
    })
  );
});

test("Staff onboarding: valid panelCode succeeds; guessed schoolId or wrong panelCode fails", async () => {
  await seedSchoolA();
  const studentDb = testEnv.authenticatedContext(STUDENT_1_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const now = pastDate(1000);

  await assertFails(
    studentDb
      .collection("schools")
      .doc(SCHOOL_A_ID)
      .collection("admins")
      .doc(STUDENT_1_UID)
      .set({
        uid: STUDENT_1_UID,
        schoolId: SCHOOL_A_ID,
        schoolName: "Escola Estadual Horizonte",
        city: "Campinas",
        state: "SP",
        role: "staff",
        panelCode: "PNL-WRONG-0000",
        joinedAt: now,
      })
  );
  await assertFails(
    studentDb
      .collection("schools")
      .doc(SCHOOL_A_ID)
      .collection("admins")
      .doc(STUDENT_1_UID)
      .set({
        uid: STUDENT_1_UID,
        schoolId: SCHOOL_A_ID,
        schoolName: "Escola Estadual Horizonte",
        city: "Campinas",
        state: "SP",
        role: "owner",
        panelCode: SCHOOL_A_PANEL,
        joinedAt: now,
      })
  );

  await assertSucceeds(
    staffDb.collection("schoolPanelCodes").doc(SCHOOL_A_PANEL).get()
  );

  const joinBatch = staffDb.batch();
  joinBatch.set(
    staffDb
      .collection("schools")
      .doc(SCHOOL_A_ID)
      .collection("admins")
      .doc(STAFF_UID),
    {
      uid: STAFF_UID,
      schoolId: SCHOOL_A_ID,
      schoolName: "Escola Estadual Horizonte",
      city: "Campinas",
      state: "SP",
      role: "staff",
      panelCode: SCHOOL_A_PANEL,
      joinedAt: now,
    }
  );
  joinBatch.set(
    staffDb
      .collection("users")
      .doc(STAFF_UID)
      .collection("adminSchools")
      .doc(SCHOOL_A_ID),
    {
      uid: STAFF_UID,
      schoolId: SCHOOL_A_ID,
      schoolName: "Escola Estadual Horizonte",
      city: "Campinas",
      state: "SP",
      role: "staff",
      joinedAt: now,
    }
  );
  await assertSucceeds(joinBatch.commit());

  await assertSucceeds(staffDb.collection("schools").doc(SCHOOL_A_ID).get());
  await assertSucceeds(
    staffDb.collection("users").doc(STAFF_UID).collection("adminSchools").get()
  );
});

test("Code rotation: owner can rotate student/panel codes; staff or outsider cannot", async () => {
  await seedSchoolA();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const now = pastDate(1000);

  await staffDb
    .collection("schools")
    .doc(SCHOOL_A_ID)
    .collection("admins")
    .doc(STAFF_UID)
    .set({
      uid: STAFF_UID,
      schoolId: SCHOOL_A_ID,
      schoolName: "Escola Estadual Horizonte",
      city: "Campinas",
      state: "SP",
      role: "staff",
      panelCode: SCHOOL_A_PANEL,
      joinedAt: now,
    });

  const staffBatch = staffDb.batch();
  staffBatch.delete(staffDb.collection("schoolCodes").doc(SCHOOL_A_CODE));
  staffBatch.set(staffDb.collection("schoolCodes").doc(SCHOOL_A_CODE_NEW), {
    schoolId: SCHOOL_A_ID,
    schoolName: "Escola Estadual Horizonte",
    createdAt: now,
  });
  staffBatch.update(staffDb.collection("schools").doc(SCHOOL_A_ID), {
    accessCode: SCHOOL_A_CODE_NEW,
    updatedAt: now,
  });
  await assertFails(staffBatch.commit());

  const ownerBatch = ownerDb.batch();
  ownerBatch.delete(ownerDb.collection("schoolCodes").doc(SCHOOL_A_CODE));
  ownerBatch.set(ownerDb.collection("schoolCodes").doc(SCHOOL_A_CODE_NEW), {
    schoolId: SCHOOL_A_ID,
    schoolName: "Escola Estadual Horizonte",
    createdAt: now,
  });
  ownerBatch.update(ownerDb.collection("schools").doc(SCHOOL_A_ID), {
    accessCode: SCHOOL_A_CODE_NEW,
    updatedAt: now,
  });
  await assertSucceeds(ownerBatch.commit());

  const panelBatch = ownerDb.batch();
  panelBatch.delete(ownerDb.collection("schoolPanelCodes").doc(SCHOOL_A_PANEL));
  panelBatch.set(ownerDb.collection("schoolPanelCodes").doc(SCHOOL_A_PANEL_NEW), {
    schoolId: SCHOOL_A_ID,
    schoolName: "Escola Estadual Horizonte",
    ownerUid: OWNER_UID,
    createdAt: now,
  });
  panelBatch.update(ownerDb.collection("schools").doc(SCHOOL_A_ID), {
    panelCode: SCHOOL_A_PANEL_NEW,
    updatedAt: now,
  });
  await assertSucceeds(panelBatch.commit());
});

test("Reports: student submit, schema bounds, isolation, collectionGroup, and status workflow", async () => {
  await seedSchoolA();

  const otherOwnerDb = testEnv.authenticatedContext(OTHER_SCHOOL_OWNER_UID).firestore();
  const now = pastDate(4000);
  const batchB = otherOwnerDb.batch();
  batchB.set(otherOwnerDb.collection("schools").doc(SCHOOL_B_ID), {
    name: "Colégio Vale",
    city: "Santos",
    state: "SP",
    accessCode: SCHOOL_B_CODE,
    panelCode: SCHOOL_B_PANEL,
    ownerUid: OTHER_SCHOOL_OWNER_UID,
    createdAt: now,
    updatedAt: now,
  });
  batchB.set(
    otherOwnerDb.collection("schools").doc(SCHOOL_B_ID).collection("admins").doc(OTHER_SCHOOL_OWNER_UID),
    {
      uid: OTHER_SCHOOL_OWNER_UID,
      schoolId: SCHOOL_B_ID,
      schoolName: "Colégio Vale",
      city: "Santos",
      state: "SP",
      role: "owner",
      panelCode: SCHOOL_B_PANEL,
      joinedAt: now,
    }
  );
  batchB.set(otherOwnerDb.collection("schoolCodes").doc(SCHOOL_B_CODE), {
    schoolId: SCHOOL_B_ID,
    schoolName: "Colégio Vale",
    createdAt: now,
  });
  batchB.set(otherOwnerDb.collection("schoolPanelCodes").doc(SCHOOL_B_PANEL), {
    schoolId: SCHOOL_B_ID,
    schoolName: "Colégio Vale",
    ownerUid: OTHER_SCHOOL_OWNER_UID,
    createdAt: now,
  });
  await assertSucceeds(batchB.commit());

  const student1Db = testEnv.authenticatedContext(STUDENT_1_UID).firestore();
  const student2Db = testEnv.authenticatedContext(STUDENT_2_UID).firestore();
  const ownerADb = testEnv.authenticatedContext(OWNER_UID).firestore();

  const reportRef = student1Db
    .collection("schools")
    .doc(SCHOOL_A_ID)
    .collection("reports")
    .doc("rep_001");

  await assertFails(
    reportRef.set({
      protocolCode: "PRT-7K9M-2041",
      schoolId: SCHOOL_A_ID,
      schoolName: "Escola Estadual Horizonte",
      reporterUid: STUDENT_1_UID,
      category: "verbal",
      severity: "media",
      location: "patio",
      incidentPeriod: "Hoje, intervalo",
      description: "Muito curto",
      status: "recebida",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    reportRef.set({
      id: "rep_001",
      protocolCode: "PRT-7K9M-2041",
      schoolId: SCHOOL_A_ID,
      schoolName: "Escola Estadual Horizonte",
      reporterUid: STUDENT_1_UID,
      category: "verbal",
      severity: "media",
      location: "patio",
      incidentPeriod: "Hoje, intervalo",
      description: "Relato detalhado com mais de vinte caracteres para validação.",
      status: "recebida",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    reportRef.set({
      protocolCode: "PRT-7K9M-2041",
      schoolId: SCHOOL_A_ID,
      schoolName: "Escola Estadual Horizonte",
      reporterUid: STUDENT_1_UID,
      category: "verbal",
      severity: "media",
      location: "patio",
      incidentPeriod: "Hoje, intervalo",
      description: "Relato detalhado com mais de vinte caracteres para validação.",
      status: "resolvida",
      createdAt: now,
      updatedAt: now,
    })
  );

  const submitBatch = student1Db.batch();
  submitBatch.set(reportRef, {
    protocolCode: "PRT-7K9M-2041",
    schoolId: SCHOOL_A_ID,
    schoolName: "Escola Estadual Horizonte",
    reporterUid: STUDENT_1_UID,
    category: "verbal",
    severity: "urgente",
    location: "patio",
    incidentPeriod: "Hoje, intervalo da manhã",
    description: "Um grupo tem feito ameaças e xingamentos repetidos no pátio durante o intervalo.",
    status: "recebida",
    createdAt: now,
    updatedAt: now,
  });
  submitBatch.set(
    student1Db.collection("users").doc(STUDENT_1_UID).collection("myReports").doc("rep_001"),
    {
      uid: STUDENT_1_UID,
      schoolId: SCHOOL_A_ID,
      reportId: "rep_001",
      protocolCode: "PRT-7K9M-2041",
      createdAt: now,
    }
  );
  await assertSucceeds(submitBatch.commit());

  await assertFails(
    student2Db.collection("users").doc(STUDENT_1_UID).collection("myReports").get()
  );

  await assertSucceeds(
    student1Db
      .collectionGroup("reports")
      .where("reporterUid", "==", STUDENT_1_UID)
      .orderBy("updatedAt", "desc")
      .get()
  );
  await assertFails(student1Db.collectionGroup("reports").get());

  await assertFails(
    student2Db.collection("schools").doc(SCHOOL_A_ID).collection("reports").doc("rep_001").get()
  );
  await assertFails(
    student2Db.collection("schools").doc(SCHOOL_A_ID).collection("reports").get()
  );

  await assertFails(
    otherOwnerDb.collection("schools").doc(SCHOOL_A_ID).collection("reports").get()
  );
  await assertFails(
    otherOwnerDb.collection("schools").doc(SCHOOL_A_ID).collection("reports").doc("rep_001").get()
  );

  await assertFails(
    reportRef.update({
      status: "resolvida",
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(
    ownerADb
      .collection("schools")
      .doc(SCHOOL_A_ID)
      .collection("reports")
      .orderBy("updatedAt", "desc")
      .get()
  );
  await assertSucceeds(
    ownerADb
      .collection("schools")
      .doc(SCHOOL_A_ID)
      .collection("reports")
      .doc("rep_001")
      .update({
        status: "em_analise",
        updatedAt: pastDate(500),
      })
  );
});

test("Anonymous two-way chat: role spoofing blocked and messages are immutable", async () => {
  await seedSchoolA();
  const student1Db = testEnv.authenticatedContext(STUDENT_1_UID).firestore();
  const student2Db = testEnv.authenticatedContext(STUDENT_2_UID).firestore();
  const ownerADb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const now = pastDate(3000);

  const reportPath = student1Db
    .collection("schools")
    .doc(SCHOOL_A_ID)
    .collection("reports")
    .doc("rep_chat_1");

  await assertSucceeds(
    reportPath.set({
      protocolCode: "PRT-1122-3344",
      schoolId: SCHOOL_A_ID,
      schoolName: "Escola Estadual Horizonte",
      reporterUid: STUDENT_1_UID,
      category: "cyberbullying",
      severity: "media",
      location: "redes_sociais",
      incidentPeriod: "Ontem à noite",
      description: "Perfis anônimos estão espalhando boatos no grupo da turma desde ontem.",
      status: "recebida",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    reportPath.collection("messages").doc("msg_spoof").set({
      senderRole: "escola",
      text: "Oi, sou da coordenação",
      reporterUid: STUDENT_1_UID,
      createdAt: pastDate(1000),
    })
  );

  await assertFails(
    ownerADb
      .collection("schools")
      .doc(SCHOOL_A_ID)
      .collection("reports")
      .doc("rep_chat_1")
      .collection("messages")
      .doc("msg_spoof_2")
      .set({
        senderRole: "aluno",
        text: "Oi, sou o aluno",
        reporterUid: STUDENT_1_UID,
        createdAt: pastDate(1000),
      })
  );

  const studentMsgTime = pastDate(1000);
  const sBatch = student1Db.batch();
  sBatch.set(reportPath.collection("messages").doc("msg_1"), {
    senderRole: "aluno",
    text: "Aconteceu novamente hoje pela manhã.",
    reporterUid: STUDENT_1_UID,
    createdAt: studentMsgTime,
  });
  sBatch.update(reportPath, {
    lastMessageSenderRole: "aluno",
    lastMessageAt: studentMsgTime,
    updatedAt: studentMsgTime,
  });
  await assertSucceeds(sBatch.commit());

  const schoolMsgTime = pastDate(500);
  const adminReportRef = ownerADb
    .collection("schools")
    .doc(SCHOOL_A_ID)
    .collection("reports")
    .doc("rep_chat_1");
  const aBatch = ownerADb.batch();
  aBatch.set(adminReportRef.collection("messages").doc("msg_2"), {
    senderRole: "escola",
    text: "Recebemos sua mensagem e já estamos acolhendo o caso com sigilo.",
    reporterUid: STUDENT_1_UID,
    createdAt: schoolMsgTime,
  });
  aBatch.update(adminReportRef, {
    lastMessageSenderRole: "escola",
    lastMessageAt: schoolMsgTime,
    updatedAt: schoolMsgTime,
  });
  await assertSucceeds(aBatch.commit());

  await assertFails(
    student2Db
      .collection("schools")
      .doc(SCHOOL_A_ID)
      .collection("reports")
      .doc("rep_chat_1")
      .collection("messages")
      .get()
  );

  await assertFails(
    reportPath.collection("messages").doc("msg_1").update({ text: "Editado" })
  );
  await assertFails(reportPath.collection("messages").doc("msg_1").delete());
});

test("Panel password: unique across schools, changeable by admin, and grants staff onboarding", async () => {
  await seedSchoolA();
  const ownerADb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const otherOwnerDb = testEnv.authenticatedContext(OTHER_SCHOOL_OWNER_UID).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(STUDENT_1_UID).firestore();
  const now = pastDate(2000);

  const pwHash1 = "a".repeat(64);
  const pwHash2 = "b".repeat(64);

  // Seed School B
  const batchB = otherOwnerDb.batch();
  batchB.set(otherOwnerDb.collection("schools").doc(SCHOOL_B_ID), {
    name: "Colégio Vale",
    city: "Santos",
    state: "SP",
    accessCode: SCHOOL_B_CODE,
    panelCode: SCHOOL_B_PANEL,
    ownerUid: OTHER_SCHOOL_OWNER_UID,
    createdAt: now,
    updatedAt: now,
  });
  batchB.set(
    otherOwnerDb.collection("schools").doc(SCHOOL_B_ID).collection("admins").doc(OTHER_SCHOOL_OWNER_UID),
    {
      uid: OTHER_SCHOOL_OWNER_UID,
      schoolId: SCHOOL_B_ID,
      schoolName: "Colégio Vale",
      city: "Santos",
      state: "SP",
      role: "owner",
      panelCode: SCHOOL_B_PANEL,
      joinedAt: now,
    }
  );
  batchB.set(otherOwnerDb.collection("schoolCodes").doc(SCHOOL_B_CODE), {
    schoolId: SCHOOL_B_ID,
    schoolName: "Colégio Vale",
    createdAt: now,
  });
  batchB.set(otherOwnerDb.collection("schoolPanelCodes").doc(SCHOOL_B_PANEL), {
    schoolId: SCHOOL_B_ID,
    schoolName: "Colégio Vale",
    ownerUid: OTHER_SCHOOL_OWNER_UID,
    createdAt: now,
  });
  await assertSucceeds(batchB.commit());

  // Outsider cannot create or list schoolPanelPasswords
  await assertFails(outsiderDb.collection("schoolPanelPasswords").get());
  await assertFails(
    outsiderDb.collection("schoolPanelPasswords").doc(pwHash1).set({
      schoolId: SCHOOL_A_ID,
      schoolName: "Escola Estadual Horizonte",
      ownerUid: OWNER_UID,
      createdAt: now,
    })
  );

  // School A sets pwHash1
  const setPwBatch = ownerADb.batch();
  setPwBatch.set(ownerADb.collection("schoolPanelPasswords").doc(pwHash1), {
    schoolId: SCHOOL_A_ID,
    schoolName: "Escola Estadual Horizonte",
    ownerUid: OWNER_UID,
    createdAt: now,
  });
  setPwBatch.update(ownerADb.collection("schools").doc(SCHOOL_A_ID), {
    panelPasswordHash: pwHash1,
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(setPwBatch.commit());

  // School B cannot claim the same password pwHash1
  const dupPwBatch = otherOwnerDb.batch();
  dupPwBatch.set(otherOwnerDb.collection("schoolPanelPasswords").doc(pwHash1), {
    schoolId: SCHOOL_B_ID,
    schoolName: "Colégio Vale",
    ownerUid: OTHER_SCHOOL_OWNER_UID,
    createdAt: now,
  });
  dupPwBatch.update(otherOwnerDb.collection("schools").doc(SCHOOL_B_ID), {
    panelPasswordHash: pwHash1,
    updatedAt: pastDate(800),
  });
  await assertFails(dupPwBatch.commit());

  // School A updates password from pwHash1 to pwHash2
  const updatePwBatch = ownerADb.batch();
  updatePwBatch.delete(ownerADb.collection("schoolPanelPasswords").doc(pwHash1));
  updatePwBatch.set(ownerADb.collection("schoolPanelPasswords").doc(pwHash2), {
    schoolId: SCHOOL_A_ID,
    schoolName: "Escola Estadual Horizonte",
    ownerUid: OWNER_UID,
    createdAt: pastDate(500),
  });
  updatePwBatch.update(ownerADb.collection("schools").doc(SCHOOL_A_ID), {
    panelPasswordHash: pwHash2,
    updatedAt: pastDate(500),
  });
  await assertSucceeds(updatePwBatch.commit());

  // Staff cannot join with old password hash (pwHash1)
  await assertFails(
    staffDb.collection("schools").doc(SCHOOL_A_ID).collection("admins").doc(STAFF_UID).set({
      uid: STAFF_UID,
      schoolId: SCHOOL_A_ID,
      schoolName: "Escola Estadual Horizonte",
      city: "Equipe",
      state: "BR",
      role: "staff",
      panelPasswordHash: pwHash1,
      joinedAt: pastDate(300),
    })
  );

  // Staff looks up pwHash2 and joins School A using panelPasswordHash
  await assertSucceeds(staffDb.collection("schoolPanelPasswords").doc(pwHash2).get());
  const joinViaPwBatch = staffDb.batch();
  joinViaPwBatch.set(
    staffDb.collection("schools").doc(SCHOOL_A_ID).collection("admins").doc(STAFF_UID),
    {
      uid: STAFF_UID,
      schoolId: SCHOOL_A_ID,
      schoolName: "Escola Estadual Horizonte",
      city: "Equipe",
      state: "BR",
      role: "staff",
      panelPasswordHash: pwHash2,
      joinedAt: pastDate(200),
    }
  );
  joinViaPwBatch.set(
    staffDb.collection("users").doc(STAFF_UID).collection("adminSchools").doc(SCHOOL_A_ID),
    {
      uid: STAFF_UID,
      schoolId: SCHOOL_A_ID,
      schoolName: "Escola Estadual Horizonte",
      city: "Equipe",
      state: "BR",
      role: "staff",
      joinedAt: pastDate(200),
    }
  );
  await assertSucceeds(joinViaPwBatch.commit());
  await assertSucceeds(staffDb.collection("schools").doc(SCHOOL_A_ID).get());
  await assertSucceeds(
    staffDb.collection("users").doc(STAFF_UID).collection("adminSchools").orderBy("joinedAt", "desc").get()
  );
});

test("Student linkedSchools: persisted per Google account UID and isolated across users", async () => {
  await seedSchoolA();
  const student1Db = testEnv.authenticatedContext(STUDENT_1_UID).firestore();
  const student2Db = testEnv.authenticatedContext(STUDENT_2_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = pastDate(1000);

  // Unauthenticated blocked
  await assertFails(
    unauthDb.collection("users").doc(STUDENT_1_UID).collection("linkedSchools").get()
  );

  // Student 1 links School A
  await assertSucceeds(
    student1Db
      .collection("users")
      .doc(STUDENT_1_UID)
      .collection("linkedSchools")
      .doc(SCHOOL_A_ID)
      .set({
        uid: STUDENT_1_UID,
        schoolId: SCHOOL_A_ID,
        schoolName: "Escola Estadual Horizonte",
        accessCode: SCHOOL_A_CODE,
        linkedAt: now,
      })
  );

  // Student 1 can list their linked schools ordered by linkedAt desc
  await assertSucceeds(
    student1Db
      .collection("users")
      .doc(STUDENT_1_UID)
      .collection("linkedSchools")
      .orderBy("linkedAt", "desc")
      .get()
  );

  // Cannot link non-existent school
  await assertFails(
    student1Db
      .collection("users")
      .doc(STUDENT_1_UID)
      .collection("linkedSchools")
      .doc("non_existent_school")
      .set({
        uid: STUDENT_1_UID,
        schoolId: "non_existent_school",
        schoolName: "Fake School",
        accessCode: "ESC-0000",
        linkedAt: now,
      })
  );

  // Student 2 cannot read or overwrite Student 1's linked schools
  await assertFails(
    student2Db.collection("users").doc(STUDENT_1_UID).collection("linkedSchools").get()
  );
  await assertFails(
    student2Db
      .collection("users")
      .doc(STUDENT_1_UID)
      .collection("linkedSchools")
      .doc(SCHOOL_A_ID)
      .delete()
  );
});



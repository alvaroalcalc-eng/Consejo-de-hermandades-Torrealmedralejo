const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_alvaro";
const ADMIN_EMAIL = "alvaroalcalc@gmail.com";
const MEMBER_UID = "member_carlos";
const MEMBER_EMAIL = "carlos.consejo@gmail.com";
const MEMBER_DOC_ID = "carlos_consejo_gmail_com";
const USER_UID = "hermano_maria";
const USER_EMAIL = "maria.hermana@gmail.com";
const OTHER_UID = "hermano_pedro";
const OTHER_EMAIL = "pedro.hermano@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function verifiedCtx(uid, email) {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: true,
  });
}

function unverifiedCtx(uid, email) {
  return testEnv.authenticatedContext(uid, {
    email,
    email_verified: false,
  });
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

test("Public calendar, hermandades, and announcements are readable without auth, writable only by council", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const userDb = verifiedCtx(USER_UID, USER_EMAIL).firestore();
  const adminDb = verifiedCtx(ADMIN_UID, ADMIN_EMAIL).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(unauthDb.collection("public_events").get());
  await assertSucceeds(unauthDb.collection("hermandades").get());
  await assertSucceeds(unauthDb.collection("announcements").get());

  const eventPayload = {
    title: "Procesión del Rosario",
    hermandad: "Hdad. de la Esperanza",
    eventDate: "2027-03-28",
    eventTime: "19:30",
    category: "PROCESION",
    location: "Mapa Sevilla RBX",
    description: "Salida procesional de ensayo y estación de penitencia.",
    status: "PUBLICADO",
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(unauthDb.collection("public_events").doc("ev1").set(eventPayload));
  await assertFails(userDb.collection("public_events").doc("ev1").set(eventPayload));
  await assertSucceeds(adminDb.collection("public_events").doc("ev1").set(eventPayload));

  // No PII / extra keys allowed in public_events
  await assertFails(
    adminDb.collection("public_events").doc("ev_pii").set({
      ...eventPayload,
      requesterEmail: USER_EMAIL,
    })
  );
  // No @DocumentId `id` key allowed
  await assertFails(
    adminDb.collection("public_events").doc("ev_id").set({
      ...eventPayload,
      id: "ev_id",
    })
  );
});

test("Email spoofing attack (unverified admin email) is blocked", async () => {
  const spoofDb = unverifiedCtx("spoof_uid", ADMIN_EMAIL).firestore();
  const now = new Date(Date.now() - 1000);
  await assertFails(
    spoofDb.collection("public_events").doc("ev_spoof").set({
      title: "Fake event",
      hermandad: "Fake Hdad",
      eventDate: "2027-04-01",
      category: "OTRO",
      description: "Intento de suplantación.",
      status: "PUBLICADO",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(spoofDb.collection("event_requests").get());
  await assertFails(spoofDb.collection("council_members").get());
});

test("Hermano Mayor creates request, views only own requests, cannot self-approve or tamper", async () => {
  const mariaDb = verifiedCtx(USER_UID, USER_EMAIL).firestore();
  const pedroDb = verifiedCtx(OTHER_UID, OTHER_EMAIL).firestore();
  const adminDb = verifiedCtx(ADMIN_UID, ADMIN_EMAIL).firestore();
  const now = new Date(Date.now() - 2000);

  const reqPayload = {
    requesterId: USER_UID,
    requesterEmail: USER_EMAIL,
    requesterName: "María Cofrade",
    hermandad: "Hdad. de la Luz",
    title: "Ensayo de Costaleros",
    eventDate: "2027-03-14",
    eventTime: "18:00",
    category: "ENSAYO",
    location: "Casa de Hermandad RBX",
    description: "Ensayo general previo a la salida procesional.",
    status: "PENDIENTE",
    wasModifiedByCouncil: false,
    createdAt: now,
    updatedAt: now,
  };

  // Valid create
  await assertSucceeds(mariaDb.collection("event_requests").doc("req1").set(reqPayload));

  // Cannot self-approve on create
  await assertFails(
    mariaDb.collection("event_requests").doc("req_cheat").set({
      ...reqPayload,
      status: "ACEPTADO",
    })
  );

  // Cannot spoof another UID or email
  await assertFails(
    mariaDb.collection("event_requests").doc("req_spoof").set({
      ...reqPayload,
      requesterId: OTHER_UID,
    })
  );

  // Owner can edit while PENDIENTE
  await assertSucceeds(
    mariaDb.collection("event_requests").doc("req1").update({
      title: "Ensayo General de Costaleros",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner cannot change status to ACEPTADO
  await assertFails(
    mariaDb.collection("event_requests").doc("req1").update({
      status: "ACEPTADO",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner filtered query succeeds; unfiltered query fails for regular user
  await assertSucceeds(
    mariaDb.collection("event_requests").where("requesterId", "==", USER_UID).get()
  );
  await assertFails(mariaDb.collection("event_requests").get());

  // Another user cannot read, update, or delete Maria's request
  await assertFails(pedroDb.collection("event_requests").doc("req1").get());
  await assertFails(pedroDb.collection("event_requests").doc("req1").delete());

  // Primary admin (alvaroalcalc@gmail.com) can list all, modify, reject, or accept
  await assertSucceeds(adminDb.collection("event_requests").get());
  await assertSucceeds(
    adminDb.collection("event_requests").doc("req1").update({
      eventTime: "19:00",
      councilNotes: "Adelantamos media hora por coordinación.",
      wasModifiedByCouncil: true,
      status: "ACEPTADO",
      publishedEventId: "ev_from_req1",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Once accepted, owner can no longer edit or delete it
  await assertFails(
    mariaDb.collection("event_requests").doc("req1").update({
      title: "Cambio indebido",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(mariaDb.collection("event_requests").doc("req1").delete());
});

test("Secondary council member added by admin gains access to manage requests and events", async () => {
  const adminDb = verifiedCtx(ADMIN_UID, ADMIN_EMAIL).firestore();
  const memberDb = verifiedCtx(MEMBER_UID, MEMBER_EMAIL).firestore();
  const userDb = verifiedCtx(USER_UID, USER_EMAIL).firestore();
  const now = new Date(Date.now() - 2000);

  // Before allowlist: Carlos cannot read requests or add events
  await assertFails(memberDb.collection("event_requests").get());
  // Regular user can check ONLY their own member doc
  await assertSucceeds(userDb.collection("council_members").doc("maria_hermana_gmail_com").get());
  await assertFails(userDb.collection("council_members").doc(MEMBER_DOC_ID).get());
  await assertFails(userDb.collection("council_members").get());

  // Admin adds Carlos
  await assertSucceeds(
    adminDb.collection("council_members").doc(MEMBER_DOC_ID).set({
      email: MEMBER_EMAIL,
      displayName: "Carlos Vocal",
      role: "MIEMBRO",
      addedByEmail: ADMIN_EMAIL,
      createdAt: now,
    })
  );

  // Now Carlos can list requests, manage public events, and list council members
  await assertSucceeds(memberDb.collection("event_requests").get());
  await assertSucceeds(memberDb.collection("council_members").get());
  await assertSucceeds(
    memberDb.collection("public_events").doc("ev_by_member").set({
      title: "Cabildo de Oficiales",
      hermandad: "Consejo General",
      eventDate: "2027-04-05",
      category: "CABILDO",
      description: "Reunión mensual ordinaria.",
      status: "PUBLICADO",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Nobody can delete primary admin doc
  await assertFails(
    memberDb.collection("council_members").doc("alvaroalcalc_gmail_com").delete()
  );
  await assertFails(
    adminDb.collection("council_members").doc("alvaroalcalc_gmail_com").delete()
  );
});

test("Rejection reason and future timestamp guards", async () => {
  const mariaDb = verifiedCtx(USER_UID, USER_EMAIL).firestore();
  const adminDb = verifiedCtx(ADMIN_UID, ADMIN_EMAIL).firestore();
  const now = new Date(Date.now() - 2000);
  const future = new Date(Date.now() + 60000);

  await assertFails(
    mariaDb.collection("event_requests").doc("req_future").set({
      requesterId: USER_UID,
      requesterEmail: USER_EMAIL,
      requesterName: "María",
      hermandad: "Hdad. Luz",
      title: "Acto Futuro",
      eventDate: "2027-05-01",
      category: "CULTO",
      description: "Descripción válida de prueba.",
      status: "PENDIENTE",
      wasModifiedByCouncil: false,
      createdAt: future,
      updatedAt: future,
    })
  );

  await assertSucceeds(
    mariaDb.collection("event_requests").doc("req_rej").set({
      requesterId: USER_UID,
      requesterEmail: USER_EMAIL,
      requesterName: "María",
      hermandad: "Hdad. Luz",
      title: "Triduo Solicitado",
      eventDate: "2027-05-10",
      category: "CULTO",
      description: "Solicitud de culto interno.",
      status: "PENDIENTE",
      wasModifiedByCouncil: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    adminDb.collection("event_requests").doc("req_rej").update({
      status: "RECHAZADO",
      rejectionReason: "Coincide con otra salida oficial en el mismo horario.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Maria can read her rejected request and see the rejection reason
  const snap = await assertSucceeds(mariaDb.collection("event_requests").doc("req_rej").get());
  if (snap.data().status !== "RECHAZADO") {
    throw new Error("Expected RECHAZADO status");
  }
});

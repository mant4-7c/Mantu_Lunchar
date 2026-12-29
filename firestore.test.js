const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_launcher_01";
const BOB_UID = "bob_launcher_02";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 2000) {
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

test("Unauthenticated users cannot read or write any launcher data", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("layouts").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("telemetry")
      .doc("evt_1")
      .set({
        userId: ALICE_UID,
        eventType: "APP_LAUNCH",
        label: "Camera",
        durationMs: 42,
        severity: "INFO",
        details: "ok",
        deviceModel: "Pixel 9",
        createdAt: pastDate(),
      })
  );
});

test("UserProfile: owner create, preference update, security update, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      activeLayoutId: "layout_obsidian",
      activeThemeId: "theme_obsidian",
      themeMode: "DARK",
      languageCode: "en",
      biometricEnabled: false,
      mfaEnabled: false,
      onboardingCompleted: false,
      voiceControlEnabled: true,
      cameraGestureEnabled: false,
      encryptionKeyFingerprint: "fp_abc123",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Action 1: Update preferences
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "LIGHT",
      languageCode: "es",
      onboardingCompleted: true,
      updatedAt: pastDate(1000),
    })
  );

  // Action 2: Update security & MFA controls
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      biometricEnabled: true,
      mfaEnabled: true,
      mfaPinHash: "sha256_salted_hash_value",
      updatedAt: pastDate(500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Tampered",
      createdAt: pastDate(100),
      updatedAt: pastDate(100),
    })
  );

  // Reject shadow field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(100),
    })
  );

  // Reject cross-user read and root users list
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(aliceDb.collection("users").get());
});

test("LauncherLayout: owner create, partial update, list query, and security bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);
  const layoutsRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("layouts");

  await assertSucceeds(
    layoutsRef.doc("layout_trek_command").set({
      userId: ALICE_UID,
      name: "TREK Command Deck",
      templateKey: "TREK_COMMAND",
      gridColumns: 4,
      gridRows: 6,
      wallpaperKey: "trek_oled",
      iconScale: 1.0,
      showLabels: true,
      items: [
        {
          tileId: "tile_lcars_clock",
          title: "STARDATE CLOCK",
          tileType: "LCARS_CLOCK",
          col: 0,
          row: 0,
          colSpan: 4,
          rowSpan: 2,
          pageIndex: 0,
          xFrac: 0.24,
          yFrac: 0.08,
          wFrac: 0.72,
          hFrac: 0.20,
          targetPackage: "",
          accentHex: "#FF9900",
          bgHex: "#14100A",
          pluginId: "",
        },
      ],
      gestureMappings: {
        swipeUp: "OPEN_DRAWER",
        swipeDown: "VOICE_COMMAND",
        doubleTap: "EDIT_MODE",
        cameraWave: "NEXT_LAYOUT",
      },
      encryptedPrivateMeta: "v1:iv:ciphertext",
      deviceOrigin: "Pixel 9 Pro",
      version: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner list succeeds (also works on empty collection)
  await assertSucceeds(layoutsRef.get());

  // Partial update preserving createdAt
  await assertSucceeds(
    layoutsRef.doc("layout_trek_command").update({
      gridColumns: 5,
      gridRows: 7,
      version: 2,
      updatedAt: pastDate(1000),
    })
  );

  // Reject invalid grid bounds & forbidden @DocumentId "id" key
  await assertFails(
    layoutsRef.doc("layout_bad_grid").set({
      id: "layout_bad_grid",
      userId: ALICE_UID,
      name: "Bad",
      templateKey: "CUSTOM",
      gridColumns: 20,
      gridRows: 6,
      wallpaperKey: "obsidian",
      iconScale: 1.0,
      showLabels: true,
      items: [],
      gestureMappings: {},
      encryptedPrivateMeta: "",
      deviceOrigin: "Pixel",
      version: 1,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    layoutsRef.doc("layout_future").set({
      userId: ALICE_UID,
      name: "Future",
      templateKey: "CUSTOM",
      gridColumns: 4,
      gridRows: 6,
      wallpaperKey: "obsidian",
      iconScale: 1.0,
      showLabels: true,
      items: [],
      gestureMappings: {},
      encryptedPrivateMeta: "",
      deviceOrigin: "Pixel",
      version: 1,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Cross-user isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("layouts").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("layouts")
      .doc("layout_trek_command")
      .delete()
  );
});

test("LauncherThemeConfig & InstalledPlugin: create, update, and ownership isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(8000);

  const themeRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("themes")
    .doc("theme_cobalt");

  await assertSucceeds(
    themeRef.set({
      userId: ALICE_UID,
      name: "Cobalt Slate",
      accentHex: "#3B82F6",
      surfaceHex: "#111827",
      cornerRadiusDp: 18,
      glassOpacity: 0.72,
      iconShape: "SQUIRCLE",
      fontScale: 1.0,
      darkSurface: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    themeRef.update({
      cornerRadiusDp: 24,
      iconShape: "CIRCLE",
      updatedAt: pastDate(500),
    })
  );

  const pluginRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("plugins")
    .doc("plugin_sysmon");

  await assertSucceeds(
    pluginRef.set({
      userId: ALICE_UID,
      pluginKey: "dev.forma.sys_monitor",
      name: "System Monitor Tile",
      author: "Forma SDK",
      version: "1.2.0",
      category: "WIDGET",
      enabled: true,
      configJson: "{\"refreshMs\":2000,\"showMemory\":true}",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    pluginRef.update({
      enabled: false,
      updatedAt: pastDate(500),
    })
  );

  // Immutable pluginKey cannot change
  await assertFails(
    pluginRef.update({
      pluginKey: "dev.evil.hijack",
      updatedAt: pastDate(400),
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("plugins").get()
  );
});

test("TelemetryEvent: owner append & read succeed, update forbidden, cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const evtRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("telemetry")
    .doc("evt_001");

  await assertSucceeds(
    evtRef.set({
      userId: ALICE_UID,
      eventType: "CAMERA_GESTURE",
      label: "Wave Next Page",
      durationMs: 18,
      severity: "INFO",
      details: "Luminance delta 42.5",
      deviceModel: "Pixel 9",
      createdAt: pastDate(1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("telemetry").get()
  );

  // Telemetry is append-only (updates rejected)
  await assertFails(evtRef.update({ label: "Tampered" }));

  // Owner can prune old logs
  await assertSucceeds(evtRef.delete());

  // Cross-user rejected
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("telemetry").get()
  );
});

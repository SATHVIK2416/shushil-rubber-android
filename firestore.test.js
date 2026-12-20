const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');
const { describe, it, before, after, beforeEach } = require('node:test');
const fs = require('node:fs');

const PROJECT_ID = process.env.GCP_PROJECT || 'demo-no-project';
const ALICE = 'alice_uid_001';
const BOB = 'bob_uid_002';

function pastDate() {
  return new Date(Date.now() - 1000);
}

function futureDate() {
  return new Date(Date.now() + 60 * 60 * 1000);
}

function validPlastic(userId = ALICE, ts = pastDate()) {
  return {
    userId,
    name: 'PP Black 40',
    code: 'PP-BLK40',
    category: 'Polypropylene (PP)',
    colorName: 'Black 40',
    openingKg: 2650.0,
    purchasedKg: 0.0,
    consumedKg: 0.0,
    stockKg: 2650.0,
    minThresholdKg: 150.0,
    unitCostPerKg: 120.0,
    preferredSupplier: 'Shushil Polymers',
    notes: 'Sheet 4401',
    createdAt: ts,
    updatedAt: ts,
  };
}

function validComponent(userId = ALICE, ts = pastDate(), includeDrawing = false) {
  const base = {
    userId,
    name: 'PLASTIC BOX',
    drgNumber: 'DRG-4401-24',
    revision: 'Rev 01',
    sizeSpec: '2081 (47.0g)',
    toleranceSpec: '±0.10 mm',
    unitWeightGrams: 47.0,
    plasticComboSpec: 'mat_pp_black_40|PP Black 40|33.33;mat_pp_blue_54|PP BLUE 54|33.33',
    drawingNotes: '4-plastic blend',
    targetDailyQty: 500,
    createdAt: ts,
    updatedAt: ts,
  };
  if (includeDrawing) {
    base.drawingUri = '/data/user/0/com.aistudio.shushilrubber.kmpqvx/files/drawings/drg_1.jpg';
  }
  return base;
}

function validProductionEntry(userId = ALICE, ts = pastDate()) {
  return {
    userId,
    dateIso: '2026-12-14',
    shift: 'Morning',
    machineId: 'PRESS-01',
    operatorName: 'Ramesh',
    componentId: 'drg_4401_24',
    componentName: 'PLASTIC BOX',
    drgNumber: 'DRG-4401-24',
    sizeSpec: '2081 (47.0g)',
    plasticComboSummary: '33.3% PP Black 40 + 33.3% PP BLUE 54',
    quantityProduced: 1000,
    quantityRejected: 12,
    plasticUsedKg: 47.0,
    deductedFromStock: true,
    notes: 'Good batch',
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSupplier(userId = ALICE, ts = pastDate()) {
  return {
    userId,
    name: 'Gujarat Polymer Traders',
    contactPerson: 'Suresh Patel',
    phone: '+91 98250 11223',
    email: 'sales@gujaratpolymers.in',
    gstNumber: '24AAACG1234F1Z5',
    address: 'GIDC Vatva, Ahmedabad',
    suppliedPlastics: 'PP Black 40, ABS NAT, Nylon 6 NAT',
    leadTimeDays: 3,
    notes: 'Net 30 days',
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSupplierOrder(userId = ALICE, ts = pastDate()) {
  return {
    userId,
    poNumber: 'PO-SR-261214-101',
    supplierId: 'sup_1',
    supplierName: 'Gujarat Polymer Traders',
    plasticId: 'mat_pp_black_40',
    plasticName: 'PP Black 40',
    quantityKg: 500.0,
    unitPricePerKg: 118.5,
    totalAmount: 59250.0,
    orderDateIso: '2026-12-14',
    expectedDateIso: '2026-12-18',
    status: 'Pending',
    stockCredited: false,
    notes: 'Urgent lot',
    createdAt: ts,
    updatedAt: ts,
  };
}

describe('Shushil Rubber Firestore Security Rules', () => {
  let testEnv;

  before(async () => {
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        rules: fs.readFileSync('firestore.rules', 'utf8'),
        host: '127.0.0.1',
        port: 8787,
      },
    });
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  after(async () => {
    await testEnv.cleanup();
  });

  it('limits employees to read-only floor data and supports revocation', async () => {
    const workspace = uid => testEnv.authenticatedContext(uid).firestore().collection('users').doc(ALICE);
    const owner = workspace(ALICE);
    const viewer = workspace(BOB);
    const membership = owner.collection('employees').doc(BOB);
    const grant = {role: 'viewer'};
    await assertFails(viewer.collection('employees').doc(BOB).set(grant));
    await assertFails(membership.set({role: 'admin'}));
    await assertFails(viewer.collection('plans').get());
    await assertSucceeds(membership.set(grant));
    const plan = {date: '2026-03-01', componentId: 'part1', quantity: 1000};
    const key = '2026-03-01_part1';
    await assertSucceeds(owner.collection('plans').doc(key).set(plan));
    await assertFails(owner.collection('plans').doc(key).update({quantity: -1}));
    await assertFails(viewer.collection('plans').doc(key).set(plan));
    await assertFails(viewer.collection('components').doc('part1').set(validComponent()));
    for (const path of ['components', 'plans', 'production_entries'])
      await assertSucceeds(viewer.collection(path).get());
    for (const path of ['employees', 'plastics', 'supplier_orders', 'suppliers'])
      await assertFails(viewer.collection(path).get());
    const image = {image: require('firebase/compat/app').default.firestore.Blob.fromUint8Array(new Uint8Array([1,2]))};
    await assertSucceeds(owner.collection('drawings').doc('part1').set(image));
    await assertFails(owner.collection('drawings').doc('part1').set({image: 'invalid'}));
    await assertSucceeds(viewer.collection('drawings').doc('part1').get());
    await assertFails(viewer.collection('drawings').doc('part1').set(image));
    await assertSucceeds(membership.delete());
    await assertFails(viewer.collection('drawings').doc('part1').get());
    await assertFails(viewer.collection('production_entries').get());
  });

  it('denies unauthenticated access to all user collections and root documents', async () => {
    const anonDb = testEnv.unauthenticatedContext().firestore();
    await assertFails(anonDb.collection('users').doc(ALICE).collection('plastics').get());
    await assertFails(anonDb.collection('users').doc(ALICE).collection('plastics').doc('mat_1').set(validPlastic()));
    await assertFails(anonDb.collection('users').doc(ALICE).collection('components').get());
    await assertFails(anonDb.collection('users').doc(ALICE).collection('production_entries').get());
    await assertFails(anonDb.collection('users').doc(ALICE).collection('suppliers').get());
    await assertFails(anonDb.collection('users').doc(ALICE).collection('supplier_orders').get());
    await assertFails(anonDb.collection('arbitrary').doc('doc1').set({ foo: 'bar' }));
  });

  it('allows owner full CRUD on plastics and blocks cross-user access & invalid writes', async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
    const bobDb = testEnv.authenticatedContext(BOB).firestore();
    const plasticRef = aliceDb.collection('users').doc(ALICE).collection('plastics').doc('mat_pp_black_40');

    await assertSucceeds(plasticRef.set(validPlastic()));
    await assertSucceeds(plasticRef.get());
    await assertSucceeds(aliceDb.collection('users').doc(ALICE).collection('plastics').get());

    // Valid stock update (add purchased stock)
    await assertSucceeds(
      plasticRef.update({
        purchasedKg: 100.0,
        stockKg: 2750.0,
        updatedAt: pastDate(),
      })
    );

    // Reject immutable createdAt modification
    await assertFails(
      plasticRef.update({
        createdAt: pastDate(),
        updatedAt: pastDate(),
      })
    );

    // Reject extra unexpected key ("id" or "isAdmin")
    await assertFails(
      aliceDb.collection('users').doc(ALICE).collection('plastics').doc('mat_extra').set({
        ...validPlastic(),
        id: 'mat_extra',
      })
    );

    // Reject negative stock
    await assertFails(
      plasticRef.update({
        stockKg: -5.0,
        updatedAt: pastDate(),
      })
    );

    // Reject future timestamp
    await assertFails(
      aliceDb.collection('users').doc(ALICE).collection('plastics').doc('mat_future').set(
        validPlastic(ALICE, futureDate())
      )
    );

    // Reject cross-user read, list, update, delete
    const bobRef = bobDb.collection('users').doc(ALICE).collection('plastics').doc('mat_pp_black_40');
    await assertFails(bobRef.get());
    await assertFails(bobDb.collection('users').doc(ALICE).collection('plastics').get());
    await assertFails(bobRef.update({ notes: 'tampered', updatedAt: pastDate() }));
    await assertFails(bobRef.delete());

    // Owner delete succeeds
    await assertSucceeds(plasticRef.delete());
  });

  it('allows owner CRUD on components with optional drawingUri and blocks invalid payloads', async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
    const compRef = aliceDb.collection('users').doc(ALICE).collection('components').doc('drg_4401_24');

    // Create without drawingUri
    await assertSucceeds(compRef.set(validComponent(ALICE, pastDate(), false)));
    await assertSucceeds(aliceDb.collection('users').doc(ALICE).collection('components').get());

    // Update adding drawingUri
    await assertSucceeds(
      compRef.update({
        drawingUri: '/data/user/0/com.aistudio.shushilrubber.kmpqvx/files/drawings/drg_99.jpg',
        updatedAt: pastDate(),
      })
    );

    // Create with drawingUri present
    await assertSucceeds(
      aliceDb.collection('users').doc(ALICE).collection('components').doc('drg_4401_25').set(
        validComponent(ALICE, pastDate(), true)
      )
    );

    // Reject mismatched userId
    await assertFails(
      aliceDb.collection('users').doc(ALICE).collection('components').doc('drg_spoof').set(
        validComponent(BOB, pastDate(), false)
      )
    );

    // Reject empty DRG number
    await assertFails(
      aliceDb.collection('users').doc(ALICE).collection('components').doc('drg_empty').set({
        ...validComponent(),
        drgNumber: '',
      })
    );

    await assertSucceeds(compRef.delete());
  });

  it('allows owner CRUD on production entries, suppliers, and supplier orders with strict validation', async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
    const bobDb = testEnv.authenticatedContext(BOB).firestore();

    // Production entry
    const prodRef = aliceDb.collection('users').doc(ALICE).collection('production_entries').doc('prod_1');
    await assertSucceeds(prodRef.set(validProductionEntry()));
    await assertSucceeds(aliceDb.collection('users').doc(ALICE).collection('production_entries').get());
    await assertFails(bobDb.collection('users').doc(ALICE).collection('production_entries').doc('prod_1').get());
    await assertSucceeds(prodRef.delete());

    // Supplier
    const supRef = aliceDb.collection('users').doc(ALICE).collection('suppliers').doc('sup_1');
    await assertSucceeds(supRef.set(validSupplier()));
    await assertSucceeds(supRef.update({ leadTimeDays: 5, updatedAt: pastDate() }));
    await assertFails(bobDb.collection('users').doc(ALICE).collection('suppliers').doc('sup_1').delete());
    await assertSucceeds(supRef.delete());

    // Supplier Order
    const ordRef = aliceDb.collection('users').doc(ALICE).collection('supplier_orders').doc('ord_1');
    await assertSucceeds(ordRef.set(validSupplierOrder()));
    await assertSucceeds(
      ordRef.update({
        status: 'Received',
        stockCredited: true,
        updatedAt: pastDate(),
      })
    );

    // Reject invalid order status enum
    await assertFails(
      ordRef.update({
        status: 'Shipped',
        updatedAt: pastDate(),
      })
    );

    // Reject zero or negative order quantityKg
    await assertFails(
      aliceDb.collection('users').doc(ALICE).collection('supplier_orders').doc('ord_zero').set({
        ...validSupplierOrder(),
        quantityKg: 0,
      })
    );

    await assertSucceeds(ordRef.delete());
  });
});

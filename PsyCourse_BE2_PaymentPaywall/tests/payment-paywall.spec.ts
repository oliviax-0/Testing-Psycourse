import { test, expect, Page } from "@playwright/test";

// --------------------------------------------------
// ENVIRONMENT
// --------------------------------------------------

const TEST_EMAIL = process.env.TEST_EMAIL!;
const TEST_PASSWORD = process.env.TEST_PASSWORD!;

const TEST_CARD_NUMBER = process.env.TEST_CARD_NUMBER!;
const TEST_CARD_EXP_MONTH = process.env.TEST_CARD_EXP_MONTH!;
const TEST_CARD_EXP_YEAR = process.env.TEST_CARD_EXP_YEAR!;
const TEST_CARD_CVV = process.env.TEST_CARD_CVV!;

// --------------------------------------------------
// CONFIGURATION
// --------------------------------------------------

const PREMIUM_TEST = "logika-test-2";
const COURSE_PATH = "/courses/logika";
const CHECKOUT_PATH = "/checkout?package=premium";
const PAYMENT_HISTORY_PATH = "/payment-history";

// Set this to the QRIS expiry duration configured by your backend,
// plus a reasonable buffer for the Midtrans notification to arrive.
// You can override it in your .env file, for example:
// QRIS_EXPIRY_TIMEOUT_MS=1200000
const QRIS_EXPIRY_TIMEOUT_MS = Number(
  process.env.QRIS_EXPIRY_TIMEOUT_MS ?? 20 * 60 * 1000
);

// Other payment outcomes should normally resolve much faster.
const DEFAULT_PAYMENT_STATUS_TIMEOUT_MS = 5 * 60 * 1000;

// Give the whole test enough time to include the QRIS expiry wait,
// payment processing, and the remaining assertions.
const ADDITIONAL_TEST_BUFFER_MS = 10 * 60 * 1000;

const TEST_2_SLUGS = [
  "logika-test-2",
  "numerik-test-2",
  "verbal-test-2",
  "spasial-test-2",
  "memori-test-2",
];

type PaymentOutcome = "FAILED" | "CANCELED" | "EXPIRED" | "PAID";

type Payment = {
  paymentId: string;
  orderId: string;
  paymentMethod: string;
  status: string;
};

// --------------------------------------------------
// HELPER: LOGIN
// --------------------------------------------------

async function login(page: Page) {
  await page.goto("/login");

  await page.getByLabel("Email").fill(TEST_EMAIL);
  await page.getByLabel("Kata sandi").fill(TEST_PASSWORD);

  await page.getByRole("button", { name: /Masuk/i }).click();

  await expect(page).toHaveURL(/dashboard/, {
    timeout: 15000,
  });
}

// --------------------------------------------------
// HELPER: CHECK PREMIUM ACCESS
// --------------------------------------------------

async function getAccess(page: Page, slug = PREMIUM_TEST) {
  const response = await page.request.get(
    `/api/tests/${slug}/access`
  );

  expect(
    response.status(),
    `Access API returned ${response.status()} for ${slug}`
  ).toBe(200);

  const body = await response.json();

  return body.data.allowed as boolean;
}

async function expectAllTestsLocked(page: Page) {
  for (const slug of TEST_2_SLUGS) {
    expect(await getAccess(page, slug)).toBe(false);

    console.log(`PASS: ${slug} access denied.`);
  }
}

async function expectAllTestsUnlocked(page: Page) {
  for (const slug of TEST_2_SLUGS) {
    expect(await getAccess(page, slug)).toBe(true);

    console.log(`PASS: ${slug} access granted.`);
  }
}

// --------------------------------------------------
// HELPER: FREE PAYWALL
// --------------------------------------------------

async function expectFreePaywall(page: Page) {
  await page.goto(`/tests/${PREMIUM_TEST}`);

  await expect(
    page.getByRole("heading", {
      name: "Tes belum bisa dibuka",
    })
  ).toBeVisible();

  await expect(
    page.getByText(
      "Kamu belum memiliki akses ke tes ini.",
      { exact: true }
    )
  ).toBeVisible();

  expect(await getAccess(page)).toBe(false);
}

// --------------------------------------------------
// HELPER: CREATE QRIS PAYMENT
// Used for PENDING, CANCELED, EXPIRED and PAID
// --------------------------------------------------

async function createQrisPayment(page: Page): Promise<Payment> {
  await page.goto(CHECKOUT_PATH);

  await expect(
    page.getByRole("heading", {
      name: /Selesaikan Pembayaran/i,
    })
  ).toBeVisible();

  // QRIS is selected by default.
  await expect(
    page.locator('input[name="payment_cat"]').first()
  ).toBeChecked();

  const responsePromise = page.waitForResponse((response) => {
    return (
      response.url().includes("/api/payments") &&
      response.request().method() === "POST"
    );
  });

  await page.getByRole("button", {
    name: /Bayar Sekarang/i,
  }).click();

  const response = await responsePromise;

  expect(
    response.status(),
    `QRIS payment creation failed: ${await response.text()}`
  ).toBe(201);

  const body = await response.json();
  const payment = body.data as Payment;

  expect(payment.paymentId).toBeTruthy();
  expect(payment.orderId).toBeTruthy();
  expect(payment.paymentMethod).toBe("qris");
  expect(payment.status).toBe("PENDING");

  await expect(
    page.getByRole("heading", {
      name: "Instruksi Pembayaran",
    })
  ).toBeVisible({ timeout: 30000 });

  await expect(
    page.getByText(/Menunggu Pembayaran/i)
  ).toBeVisible();

  console.log(
    `PASS: QRIS payment created: ${payment.orderId}`
  );

  return payment;
}

// --------------------------------------------------
// HELPER: CREATE FAILED CREDIT CARD PAYMENT
// Used specifically for PAY-02
// --------------------------------------------------

async function createFailedCardPayment(
  page: Page
): Promise<Payment> {
  // Verify the required environment variables.
  expect(TEST_CARD_NUMBER, "Missing TEST_CARD_NUMBER").toBeTruthy();
  expect(TEST_CARD_EXP_MONTH, "Missing TEST_CARD_EXP_MONTH").toBeTruthy();
  expect(TEST_CARD_EXP_YEAR, "Missing TEST_CARD_EXP_YEAR").toBeTruthy();
  expect(TEST_CARD_CVV, "Missing TEST_CARD_CVV").toBeTruthy();

  await page.goto(CHECKOUT_PATH);

  await expect(
    page.getByRole("heading", {
      name: /Selesaikan Pembayaran/i,
    })
  ).toBeVisible();

  // Select credit card.
  await page.getByText(
    "Kartu Kredit / Debit Online",
    { exact: true }
  ).click();

  // Fill the actual labels from the PsyCourse checkout form.
  await page.getByLabel("Nomor Kartu").fill(TEST_CARD_NUMBER);

  await page
    .getByLabel("Bulan Kedaluwarsa (MM)")
    .fill(TEST_CARD_EXP_MONTH);

  await page
    .getByLabel("Tahun (YY atau YYYY)")
    .fill(TEST_CARD_EXP_YEAR);

  await page
    .getByLabel("Kode Keamanan (CVV)")
    .fill(TEST_CARD_CVV);

  // Capture payment creation.
  const responsePromise = page.waitForResponse((response) => {
    return (
      response.url().includes("/api/payments") &&
      response.request().method() === "POST"
    );
  });

  // Listen for an optional Midtrans 3DS popup.
  const popupPromise = page.waitForEvent("popup", {
    timeout: 5000,
  }).catch(() => null);

  await page.getByRole("button", {
    name: /Bayar Sekarang/i,
  }).click();

  const response = await responsePromise;

  expect(
    response.status(),
    `Credit card payment creation failed: ${await response.text()}`
  ).toBe(201);

  const body = await response.json();
  const payment = body.data as Payment;

  expect(payment.paymentId).toBeTruthy();
  expect(payment.orderId).toBeTruthy();
  expect(payment.paymentMethod).toBe("credit_card");

  console.log(
    `Credit card payment created: ${payment.orderId}`
  );

  // If Midtrans requires 3DS, complete authentication manually.
  const popup = await popupPromise;

  if (popup) {
    console.log(
      "ACTION REQUIRED: Complete the Midtrans 3DS authentication."
    );

    await popup.waitForLoadState("domcontentloaded").catch(() => {});

    // Use the Midtrans Sandbox OTP when requested.
    await popup.pause();
  }

  return payment;
}

// --------------------------------------------------
// HELPER: WAIT FOR PAYMENT STATUS
// --------------------------------------------------

async function waitForPaymentStatus(
  page: Page,
  payment: Payment,
  expectedStatus: PaymentOutcome,
  timeout = DEFAULT_PAYMENT_STATUS_TIMEOUT_MS
) {
  await expect.poll(
    async () => {
      const response = await page.request.get(
        `/api/payments?paymentId=${encodeURIComponent(
          payment.paymentId
        )}`
      );

      if (!response.ok()) {
        return "REQUEST_FAILED";
      }

      const body = await response.json();

      return body?.data?.status ?? "INVALID_RESPONSE";
    },
    {
      timeout,
      intervals: [3000, 5000, 10000],
      message: `Waiting for ${payment.orderId} to become ${expectedStatus}`,
    }
  ).toBe(expectedStatus);

  console.log(
    `PASS: ${payment.orderId} status is ${expectedStatus}.`
  );
}

// --------------------------------------------------
// HELPER: WAIT FOR QRIS PAYMENT TO EXPIRE
// Used specifically for STEP 9
// --------------------------------------------------

async function expireQrisPayment(
  page: Page,
  payment: Payment
) {
  console.log("\n==================================");
  console.log("WAITING FOR QRIS PAYMENT TO EXPIRE");
  console.log(`Order ID: ${payment.orderId}`);
  console.log("----------------------------------");
  console.log("Do NOT scan or pay this QRIS code.");
  console.log("Leave the transaction unpaid.");
  console.log(
    `Waiting up to ${Math.round(QRIS_EXPIRY_TIMEOUT_MS / 60000)} minutes for EXPIRED status.`
  );
  console.log("==================================\n");

  // Do not pause Playwright for a manual payment action.
  // The transaction must remain unpaid until its configured expiry time.
  //
  // This polling assumes the backend updates the payment record when
  // Midtrans sends its expiration notification (or when the backend
  // performs its own Midtrans status synchronization).
  await waitForPaymentStatus(
    page,
    payment,
    "EXPIRED",
    QRIS_EXPIRY_TIMEOUT_MS
  );

  // The payment page updates automatically when the backend processes
  // Midtrans's expiration notification. No manual status-check click
  // should be necessary.
  await expect(
    page.getByText(/Pembayaran Kedaluwarsa/i)
  ).toBeVisible({ timeout: 60000 });

  console.log(
    `PASS: QRIS payment ${payment.orderId} expired.`
  );
}

// --------------------------------------------------
// HELPER: COMPLETE SUCCESSFUL MIDTRANS SANDBOX PAYMENT
// Used specifically for QRIS PAID
// --------------------------------------------------

async function completeSandboxPayment(
  page: Page,
  payment: Payment
) {
  console.log("\n==================================");
  console.log("ACTION REQUIRED: PAID");
  console.log(`Order ID: ${payment.orderId}`);
  console.log("Complete the QRIS payment in Midtrans Sandbox.");
  console.log("After completing the payment, resume Playwright.");
  console.log("==================================\n");

  await page.pause();

  // The payment page updates automatically after the backend receives
  // and processes Midtrans's notification. Do not look for or click
  // a manual "Periksa Status" button.
  //
  // Poll the payment API independently to verify the persisted status.
  await waitForPaymentStatus(
    page,
    payment,
    "PAID"
  );

  // Confirm that the automatically updated payment page displays success.
  await expect(
    page.getByText(/Pembayaran Berhasil Dikonfirmasi/i)
  ).toBeVisible({ timeout: 60000 });
}

// --------------------------------------------------
// HELPER: VERIFY PAYMENT HISTORY
// --------------------------------------------------

async function expectPaymentInHistory(
  page: Page,
  payment: Payment,
  expectedStatus: string
) {
  await page.goto(PAYMENT_HISTORY_PATH);

  const row = page.locator("tr").filter({
    hasText: payment.orderId,
  });

  await expect(row).toBeVisible();
  await expect(row).toContainText(expectedStatus);

  // Refresh to verify persistence.
  await page.reload();

  const refreshedRow = page.locator("tr").filter({
    hasText: payment.orderId,
  });

  await expect(refreshedRow).toBeVisible();
  await expect(refreshedRow).toContainText(expectedStatus);

  console.log(
    `PASS: Payment history persisted for ${payment.orderId}.`
  );
}

// --------------------------------------------------
// HELPER: RUN A TEST STEP WITHOUT STOPPING THE JOURNEY
// --------------------------------------------------

async function runStep(
  failures: string[],
  stepName: string,
  action: () => Promise<void>
) {
  await test.step(stepName, async () => {
    try {
      await action();
    } catch (error) {
      const details =
        error instanceof Error
          ? `${error.name}: ${error.message}`
          : String(error);

      const failure = `${stepName} -> ${details}`;
      failures.push(failure);

      console.error("\n==================================");
      console.error(`STEP FAILED: ${stepName}`);
      console.error(details);
      console.error("Continuing with the next test step.");
      console.error("==================================\n");
    }
  });
}

// --------------------------------------------------
// MAIN E2E TEST
// --------------------------------------------------

test("E2E: Free → Paywall → Payment → Premium access", async ({
  page,
}) => {
  // Failures are collected so one failed scenario does not stop
  // the remaining steps in this end-to-end journey.
  const stepFailures: string[] = [];

  // The QRIS expiry scenario can take longer than Playwright's
  // default test timeout. Increase the timeout for this full journey.
  test.setTimeout(
    QRIS_EXPIRY_TIMEOUT_MS + ADDITIONAL_TEST_BUFFER_MS
  );

  // STEP 1: LOGIN
  await runStep(stepFailures, "STEP 1 - Login", async () => {
    expect(TEST_EMAIL).toBeTruthy();
    expect(TEST_PASSWORD).toBeTruthy();

    await login(page);

    console.log("PASS: Login successful.");
  });

  // STEP 2: VERIFY FREE ACCESS
  await runStep(stepFailures, "STEP 2 - Verify Free account", async () => {
    expect(await getAccess(page)).toBe(false);

    console.log("PASS: Free account confirmed.");
  });

  // STEP 3: PAYWALL UI
  await runStep(stepFailures, "STEP 3 - Verify paywall UI", async () => {
    await page.goto(COURSE_PATH);

    await expect(
      page.getByText(/Memerlukan paket premium/i)
    ).toBeVisible();

    await page.getByRole("button", {
      name: /Buka akses/i,
    }).first().click();

    await expect(page.getByRole("status")).toContainText(
      "Kamu masih menggunakan akun Free"
    );

    await expect(
      page.getByRole("link", {
        name: /Lihat paket akses/i,
      })
    ).toBeVisible();

    console.log("PASS: Paywall UI displayed.");
  });

  // STEP 4: DIRECT URL BYPASS
  await runStep(stepFailures, "STEP 4 - Verify direct URL protection", async () => {
    await expectFreePaywall(page);

    console.log("PASS: Direct URL access denied.");
  });

  // STEP 5: VERIFY ALL TEST 2 CATEGORIES ARE LOCKED
  await runStep(stepFailures, 
    "STEP 5 - Verify all Test 2 categories are locked",
    async () => {
      await expectAllTestsLocked(page);
    }
  );

  // STEP 6: PENDING QRIS PAYMENT
  let pendingPayment: Payment;

  await runStep(stepFailures, 
    "STEP 6 - Pending payment does not unlock Premium",
    async () => {
      pendingPayment = await createQrisPayment(page);

      expect(await getAccess(page)).toBe(false);

      console.log(
        "PASS: Pending payment does not grant Premium access."
      );
    }
  );

  // STEP 7: FAILED CREDIT CARD PAYMENT
  await runStep(stepFailures, 
    "STEP 7 - Failed credit card payment",
    async () => {
      const failedPayment = await createFailedCardPayment(page);

      // The test card should be declined by Midtrans.
      await waitForPaymentStatus(
        page,
        failedPayment,
        "FAILED"
      );

      expect(await getAccess(page)).toBe(false);

      await expectPaymentInHistory(
        page,
        failedPayment,
        "FAILED"
      );

      await expectFreePaywall(page);

      console.log(
        "PASS: Failed credit card payment did not unlock Premium."
      );
    }
  );

  // STEP 8: CANCELLED QRIS PAYMENT
  await runStep(stepFailures, 
    "STEP 8 - Cancelled QRIS payment",
    async () => {
      const cancelledPayment = await createQrisPayment(page);

      const cancelButton = page.getByRole("button", {
        name: /batalkan|cancel/i,
      });

      // Fail this scenario if the UI does not provide cancellation.
      // Returning early would incorrectly make this test step pass.
      await expect(
        cancelButton,
        "Cancellation button is missing from the payment UI."
      ).toBeVisible({ timeout: 5000 });

      await cancelButton.click();

      await waitForPaymentStatus(
        page,
        cancelledPayment,
        "CANCELED"
      );

      expect(await getAccess(page)).toBe(false);

      await expectPaymentInHistory(
        page,
        cancelledPayment,
        "CANCELED"
      );

      await expectFreePaywall(page);
    }
  );

  // STEP 9: EXPIRED QRIS PAYMENT
  await runStep(stepFailures, 
    "STEP 9 - Expired QRIS payment",
    async () => {
      const expiredPayment = await createQrisPayment(page);

      // Leave the QRIS payment unpaid and wait for its real expiry.
      await expireQrisPayment(page, expiredPayment);

      // An expired payment must not grant Premium access.
      expect(await getAccess(page)).toBe(false);

      // Verify payment history.
      await expectPaymentInHistory(
        page,
        expiredPayment,
        "EXPIRED"
      );

      // Verify the paywall remains active.
      await expectFreePaywall(page);

      console.log(
        "PASS: Expired payment did not unlock Premium."
      );
    }
  );

  // STEP 10: SUCCESSFUL QRIS PAYMENT
  let successfulPayment: Payment;

  await runStep(stepFailures, 
    "STEP 10 - Successful QRIS payment",
    async () => {
      successfulPayment = await createQrisPayment(page);

      await completeSandboxPayment(
        page,
        successfulPayment
      );

      console.log("PASS: QRIS payment confirmed.");
    }
  );

  // STEP 11: VERIFY PAYMENT HISTORY PERSISTENCE
  await runStep(stepFailures, 
    "STEP 11 - Verify successful payment history",
    async () => {
      await expectPaymentInHistory(
        page,
        successfulPayment,
        "PAID"
      );
    }
  );

  // STEP 12: VERIFY PREMIUM ACCESS FOR ALL FIVE TESTS
  await runStep(stepFailures, 
    "STEP 12 - Verify Premium access for all categories",
    async () => {
      await expectAllTestsUnlocked(page);

      console.log(
        "PASS: All five Test 2 categories are unlocked."
      );
    }
  );

  // STEP 13: VERIFY PREMIUM COURSE UI
  await runStep(stepFailures, 
    "STEP 13 - Verify Premium course page",
    async () => {
      await page.goto(COURSE_PATH);

      await expect(
        page.getByText(/Akses aktif/i)
      ).toBeVisible();

      await expect(
        page.locator('a[href="/tests/logika-test-2"]')
      ).toBeVisible();

      console.log("PASS: Premium course page accessible.");
    }
  );

  // STEP 14: LOGOUT AND VERIFY SESSION INVALIDATION
  await runStep(stepFailures, 
    "STEP 14 - Logout protection",
    async () => {
      const logoutResponse = await page.request.post(
        "/api/auth/logout"
      );

      expect(logoutResponse.status()).toBe(204);

      await page.goto(`/tests/${PREMIUM_TEST}`);

      await expect(page).toHaveURL(/\/login/);

      console.log(
        "PASS: Logged-out user cannot access Premium."
      );
    }
  );

  console.log("\n==================================");
  console.log("BROWSER E2E JOURNEY COMPLETED");
  console.log("==================================");

  if (stepFailures.length > 0) {
    console.error("\nTEST JOURNEY FINISHED WITH FAILURES:");
    stepFailures.forEach((failure, index) => {
      console.error(`${index + 1}. ${failure}`);
    });

    throw new Error(
      `The journey completed, but ${stepFailures.length} step(s) failed. ` +
      "See the failure summary above."
    );
  }

  console.log("ALL TEST STEPS PASSED.");
});

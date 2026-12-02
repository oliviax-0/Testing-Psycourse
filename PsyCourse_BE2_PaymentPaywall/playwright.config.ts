
import "dotenv/config";
import { defineConfig, devices } from "@playwright/test";

export default defineConfig({
  testDir: "./tests",

  fullyParallel: false,
  workers: 1,
  maxFailures: 0,
  retries: 0,

  reporter: [
    ["list"],
    ["html", { open: "never" }],
  ],

  timeout: 10 * 60 * 1000,

  expect: {
    timeout: 10_000,
  },

  use: {
    baseURL: process.env.BASE_URL || "http://localhost:3000",

    trace: "retain-on-failure",
    screenshot: "only-on-failure",
    video: "retain-on-failure",

    ...devices["Desktop Chrome"],
  },
});

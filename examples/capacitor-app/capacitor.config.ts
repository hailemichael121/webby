import type { CapacitorConfig } from "@capacitor/cli";

const config: CapacitorConfig = {
  appId: "com.webby.mockcommerce",
  appName: "Fable & Field",
  webDir: "../mock-commerce/dist",
  android: {
    allowMixedContent: false,
    backgroundColor: "#f4ede3",
    adjustMarginsForEdgeToEdge: "auto",
  },
};

export default config;

import baseConfig from "../../lint-staged.config.ts";

export default {
  ...baseConfig,
  "*.{ts,tsx,cts,mts}": [
    ...baseConfig["*.{ts,tsx,cts,mts}"],
    (files: string[]) => {
      const tsxFiles = files.filter((file) => file.endsWith(".tsx"));
      return tsxFiles.length > 0
        ? [`npm run lint:click-tracking -- ${tsxFiles.map((file) => JSON.stringify(file)).join(" ")}`]
        : [];
    },
  ],
};

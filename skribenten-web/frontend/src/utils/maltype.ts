import { type LetterMetadata } from "~/types/apiTypes";

export const maltyper = ["eblankett", "auto", "exstream", "brevbaker"] as const;

export function getMaltype(mal: LetterMetadata): (typeof maltyper)[number] {
  if (mal.dokumentkategoriCode === "E_BLANKETT") return "eblankett";
  if (mal.automatiskExstream) return "auto";
  switch (mal.brevsystem) {
    case "EXSTREAM":
      return "exstream";
    case "BREVBAKER":
      return "brevbaker";
  }
}

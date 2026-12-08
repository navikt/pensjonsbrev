import { VStack } from "@navikt/ds-react";
import { useQuery } from "@tanstack/react-query";

import { getPreferredLanguage } from "~/api/skribenten-api-endpoints";
import { type LetterMetadata, type SpraakKode } from "~/types/apiTypes";
import { SPRAAK_ENUM_TO_TEXT } from "~/types/nameMappings";
import { getMaltype } from "~/utils/maltype";

import BrevmalBrevbaker from "./brevmal/BrevmalBrevbaker";
import BrevmalDelautomatisk from "./brevmal/BrevmalDelautomatisk";
import BrevmalForExstream from "./brevmal/BrevmalExstream";
import EBlankett from "./brevmal/EBlankett";
import { hentDefaultValueForSpråk } from "./brevmal/TemplateUtils";
import FavoriteButton from "./FavoriteButton";

export const TemplateLoader = (props: {
  saksId: string;
  letterTemplate: LetterMetadata;
  enhetsId: string;
  onAddFavorittSuccess?: (templateId: string) => void;
}) => {
  const preferredLanguage = useQuery(getPreferredLanguage(props.saksId)).data?.spraakKode ?? null;

  return (
    <VStack align="start" flexGrow="1" gap="space-16">
      <FavoriteButton onAddFavorittSuccess={props.onAddFavorittSuccess} templateId={props.letterTemplate.id} />
      <Brevmal
        enhetsId={props.enhetsId}
        key={props.letterTemplate.id}
        letterTemplate={props.letterTemplate}
        preferredLanguage={preferredLanguage}
        saksId={props.saksId}
      />
    </VStack>
  );
};

function Brevmal({
  letterTemplate,
  preferredLanguage,
  saksId,
  enhetsId,
}: {
  letterTemplate: LetterMetadata;
  preferredLanguage: SpraakKode | null;
  saksId: string;
  enhetsId: string;
}) {
  /*
    språk i brevene kan komme i forskjellige rekkefølge, siden de også har forskjellige verdier.
    Dette er for at alle language-inputtene skal ha samme rekkefølge.
    Samtidig, er det behov å bruke denne for å sjekke hva defaultValue skal være
    */
  const displayLanguages = letterTemplate.spraak.toSorted((a, b) =>
    SPRAAK_ENUM_TO_TEXT[a].localeCompare(SPRAAK_ENUM_TO_TEXT[b]),
  );

  const defaultValues = {
    brevtittel: "",
    spraak: hentDefaultValueForSpråk(preferredLanguage, displayLanguages),
    enhetsId,
  };

  switch (getMaltype(letterTemplate)) {
    case "eblankett":
      return <EBlankett defaultValues={defaultValues} letterTemplate={letterTemplate} saksId={saksId} />;
    case "auto":
      return (
        <BrevmalDelautomatisk
          defaultValues={defaultValues}
          displayLanguages={displayLanguages}
          letterTemplate={letterTemplate}
          preferredLanguage={preferredLanguage}
          saksId={saksId}
        />
      );
    case "exstream":
      return (
        <BrevmalForExstream
          defaultValues={defaultValues}
          displayLanguages={displayLanguages}
          letterTemplate={letterTemplate}
          preferredLanguage={preferredLanguage}
          saksId={saksId}
        />
      );
    case "brevbaker":
      return (
        <BrevmalBrevbaker
          defaultValues={defaultValues}
          displayLanguages={displayLanguages}
          letterTemplate={letterTemplate}
          preferredLanguage={preferredLanguage}
          saksId={saksId}
        />
      );
  }
}

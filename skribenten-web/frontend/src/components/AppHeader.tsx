import { ExternalLinkIcon, LeaveIcon, MenuGridIcon } from "@navikt/aksel-icons";
import { ActionMenu, Box, InternalHeader, Spacer, Theme } from "@navikt/ds-react";
import { useQuery } from "@tanstack/react-query";
import { Link as RouterLink, useMatch } from "@tanstack/react-router";

import { getFeatureToggle } from "~/api/skribenten-api-endpoints";
import { SamhandlerDistributionAnnouncement } from "~/components/endreMottaker/SamhandlerDistributionAnnouncement";
import { NotificationBell } from "~/components/notifications/NotificationBell";
import { useUserInfo } from "~/hooks/useUserInfo";
import { getClickTrackingAttributes, trackClick } from "~/utils/clickTracking";

export function AppHeader() {
  const letterEditor = useMatch({ from: "/saksnummer_/$saksId/brev/$brevId", shouldThrow: false });
  const attestantEditor = useMatch({ from: "/saksnummer_/$saksId/attester/$brevId/redigering", shouldThrow: false });
  const showNotificationBell = useQuery(getFeatureToggle("nyhetsvarsling")).data?.enabled === true;

  return (
    <Box asChild borderColor="neutral-subtleA" borderWidth="0 0 1 0" height="var(--header-height)">
      <InternalHeader>
        <InternalHeader.Title as={letterEditor || attestantEditor ? "div" : "h1"}>
          <RouterLink
            css={{ color: "inherit", textDecoration: "inherit" }}
            onClick={() => trackClick({ lenketekst: "Skribenten", komponent: "toppmeny", destinasjon: "/" })}
            params={(current) => current}
            search={(current) => current}
            to="/"
          >
            Skribenten
          </RouterLink>
        </InternalHeader.Title>
        <Spacer />
        {showNotificationBell && (
          <>
            <NotificationBell />
            <SamhandlerDistributionAnnouncement />
          </>
        )}
        <UsefulLinksMenu />
        <UserDropdown />
      </InternalHeader>
    </Box>
  );
}

const DOCUMENTATION_URL = "https://navikt.github.io/pensjonsbrev/docs/main/skribenten-101.html";

function UsefulLinksMenu() {
  return (
    <ActionMenu>
      <ActionMenu.Trigger>
        <InternalHeader.Button {...getClickTrackingAttributes({ lenketekst: "Nyttige lenker", komponent: "toppmeny" })}>
          <MenuGridIcon fontSize="1.5rem" title="Nyttige lenker" />
        </InternalHeader.Button>
      </ActionMenu.Trigger>
      {/* InternalHeader is dark; the menu should follow the rest of the app. */}
      <Theme hasBackground={false} theme="light">
        <ActionMenu.Content align="end">
          <ActionMenu.Group aria-label="Nyttige lenker">
            <ActionMenu.Item
              {...getClickTrackingAttributes({
                lenketekst: "Dokumentasjon og veiledning",
                komponent: "toppmeny",
                destinasjon: DOCUMENTATION_URL,
              })}
              as="a"
              href={DOCUMENTATION_URL}
              icon={<ExternalLinkIcon />}
              rel="noopener noreferrer"
              target="_blank"
            >
              Dokumentasjon og veiledning
              <span className="aksel-sr-only"> (åpnes i ny fane)</span>
            </ActionMenu.Item>
            <ActionMenu.Item
              {...getClickTrackingAttributes({
                lenketekst: "Personvernerklæring",
                komponent: "toppmeny",
                destinasjon: "/personvern",
              })}
              as={RouterLink}
              icon={<ExternalLinkIcon />}
              rel="noopener noreferrer"
              target="_blank"
              to="/personvern"
            >
              Personvernerklæring
              <span className="aksel-sr-only"> (åpnes i ny fane)</span>
            </ActionMenu.Item>
          </ActionMenu.Group>
        </ActionMenu.Content>
      </Theme>
    </ActionMenu>
  );
}

function UserDropdown() {
  const userInfo = useUserInfo();

  return (
    <ActionMenu>
      <ActionMenu.Trigger>
        <InternalHeader.UserButton
          {...getClickTrackingAttributes({ lenketekst: "Brukermeny", komponent: "toppmeny" })}
          css={{ svg: { width: "24px", height: "24px" } }}
          description={userInfo?.navident ? `id: ${userInfo.navident}` : ""}
          name={userInfo?.name ?? ""}
        />
      </ActionMenu.Trigger>
      <ActionMenu.Content align="end">
        <ActionMenu.Group aria-label="Handlinger">
          <ActionMenu.Item
            as="a"
            href="/bff/logout"
            onClick={() => trackClick({ lenketekst: "Logg ut", komponent: "toppmeny", destinasjon: "/bff/logout" })}
          >
            Logg ut <Spacer /> <LeaveIcon aria-hidden fontSize="1.5rem" />
          </ActionMenu.Item>
        </ActionMenu.Group>
      </ActionMenu.Content>
    </ActionMenu>
  );
}

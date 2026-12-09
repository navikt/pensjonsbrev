import { css, keyframes } from "@emotion/react";
import { startOfToday } from "date-fns";
import { type SVGProps, useId } from "react";

const DECEMBER = 11;

export const isChristmasSeason = () => startOfToday().getMonth() === DECEMBER;

const jingle = keyframes`
  0% { transform: rotate(0deg); }
  20% { transform: rotate(14deg); }
  45% { transform: rotate(-11deg); }
  70% { transform: rotate(7deg); }
  88% { transform: rotate(-3deg); }
  100% { transform: rotate(0deg); }
`;

const bellSvgStyle = css`
  overflow: visible;
  transform-origin: 11px 4px;

  @media (prefers-reduced-motion: no-preference) {
    button:hover &,
    button:focus-visible &,
    &[data-open="true"] {
      animation: ${jingle} 550ms ease-in-out;
    }
  }
`;

const bellOutlineStyle = css`
  fill: currentcolor;
`;

const hatRedStyle = css`
  fill: var(--ax-bg-danger-strong);
  stroke: var(--ax-bg-raised);

  @media (forced-colors: active) {
    fill: currentcolor;
    stroke: Canvas;
  }
`;

const hatTrimStyle = css`
  fill: var(--ax-text-neutral);
  stroke: var(--ax-bg-raised);

  @media (forced-colors: active) {
    fill: Canvas;
    stroke: currentcolor;
  }
`;

type ChristmasBellIconProps = SVGProps<SVGSVGElement> & {
  open?: boolean;
  title: string;
};

export function ChristmasBellIcon({ open = false, title, ...props }: ChristmasBellIconProps) {
  const titleId = useId();

  return (
    <svg
      aria-labelledby={titleId}
      css={bellSvgStyle}
      data-open={open || undefined}
      data-testid="christmas-bell-icon"
      fill="none"
      focusable={false}
      height="1em"
      role="img"
      viewBox="0 0 24 24"
      width="1em"
      xmlns="http://www.w3.org/2000/svg"
      {...props}
    >
      <title id={titleId}>{title}</title>
      <g transform="translate(0.6 2.8) scale(0.88)">
        <path
          clipRule="evenodd"
          css={bellOutlineStyle}
          d="M12 3.75c-2.35 0-3.82.78-4.68 2.07-.89 1.33-1 3.04-1 4.54v3c0 .81-.42 1.92-.92 2.92a18 18 0 0 1-.94 1.64l-.02.03a.75.75 0 0 0 .66 1.17h4.34a3.25 3.25 0 0 0 6.32 0h4.34a.75.75 0 0 0 .62-1.17l-.08-.12c-.23-.38-.5-.85-.77-1.4-.5-.99-.92-2.11-.92-2.92v-3c0-1.5-.11-3.21-1-4.54-.86-1.29-2.33-2.07-4.68-2.07zm0 1.5c-2.35 0-3.44.69-4 1.54-.61.92-.75 2.21-.75 3.71v3c0 1.19-.58 2.58-1.08 3.59q-.18.36-.35.66h12.36q-.17-.3-.35-.66c-.5-1.01-1.08-2.4-1.08-3.59v-3c0-1.5-.14-2.79-.75-3.71-.56-.85-1.65-1.54-4-1.54m-1.24 14.49a1.8 1.8 0 0 1-.34-.49h3.16a1.75 1.75 0 0 1-2.82.49"
          fillRule="evenodd"
        />
      </g>
      <path
        css={hatRedStyle}
        d="M14.8 6.8C14.1 2.5 10.7 1.0 7.4 1.9C4.9 2.6 3.3 4.5 2.7 6.8C4.3 5.8 5.9 5.3 7.2 5.4L6.8 8.2Z"
        strokeLinejoin="round"
        strokeWidth="0.9"
      />
      <path
        css={hatTrimStyle}
        d="M5.8 7.5C8.7 6.4 11.9 5.8 15.2 5.8C16.0 5.8 16.5 6.4 16.4 7.1C16.3 7.8 15.7 8.2 14.9 8.2C12.0 8.2 9.2 8.8 6.6 9.8C5.8 10.1 5.1 9.7 4.9 9.0C4.7 8.3 5.1 7.7 5.8 7.5Z"
        strokeLinejoin="round"
        strokeWidth="0.9"
      />
      <circle css={hatTrimStyle} cx="2.5" cy="7.3" r="1.95" strokeWidth="0.9" />
    </svg>
  );
}

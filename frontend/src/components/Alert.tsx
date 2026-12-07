import type { ReactNode } from 'react';

export type AlertTone = 'error' | 'success' | 'info' | 'warning';

export interface AlertProps {
  tone?: AlertTone;
  title?: string;
  children: ReactNode;
}

/**
 * A status message.
 *
 * Errors and warnings use `role="alert"` so a screen reader announces them
 * immediately; informational messages use a polite live region so they do not
 * interrupt whatever the user is reading.
 */
export default function Alert({ tone = 'info', title, children }: AlertProps) {
  const assertive = tone === 'error' || tone === 'warning';
  return (
    <div
      className={`nrp-alert nrp-alert--${tone}`}
      role={assertive ? 'alert' : 'status'}
      aria-live={assertive ? 'assertive' : 'polite'}
    >
      {title ? <strong className="nrp-alert__title">{title}</strong> : null}
      <div>{children}</div>
    </div>
  );
}

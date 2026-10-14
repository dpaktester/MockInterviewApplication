export interface SpinnerProps {
  label?: string;
}

/** A busy indicator that also announces itself. */
export default function Spinner({ label = 'Loading…' }: SpinnerProps) {
  return (
    <div className="nrp-spinner" role="status" aria-live="polite">
      <span className="nrp-spinner__dot" aria-hidden="true" />
      <span>{label}</span>
    </div>
  );
}

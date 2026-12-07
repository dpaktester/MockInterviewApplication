import type { ServedQuestion } from '../types/api';
import type { AnswerDraft } from '../utils/answerDraft';

interface Props {
  question: ServedQuestion;
  draft: AnswerDraft;
  onChange: (draft: AnswerDraft) => void;
  disabled?: boolean;
}

/**
 * The answer input for one question.
 *
 * Which control appears is decided by `questionType` rather than by the
 * presence of options, so a mis-seeded multi-choice question with no options
 * renders as an empty choice list — a visible fault — instead of silently
 * degrading into a text box that would be scored by the wrong path.
 */
export default function QuestionCard({
  question,
  draft,
  onChange,
  disabled = false,
}: Props) {
  const type = question.questionType;

  if (type === 'TRUE_FALSE') {
    return (
      <fieldset className="nrp-answer">
        <legend className="nrp-visually-hidden">Select true or false</legend>
        {[true, false].map((value) => (
          <label key={String(value)} className="nrp-choice">
            <input
              type="radio"
              name={`tf-${question.assessmentQuestionId}`}
              checked={draft.booleanAnswer === value}
              disabled={disabled}
              onChange={() => onChange({ ...draft, booleanAnswer: value })}
            />
            <span>{value ? 'True' : 'False'}</span>
          </label>
        ))}
      </fieldset>
    );
  }

  if (type === 'MCQ_SINGLE' || type === 'MCQ_MULTI') {
    const multi = type === 'MCQ_MULTI';
    return (
      <fieldset className="nrp-answer">
        <legend className="nrp-visually-hidden">
          {multi ? 'Select all that apply' : 'Select one answer'}
        </legend>
        {question.options.length === 0 ? (
          <p className="nrp-text-muted">This question has no options to choose from.</p>
        ) : (
          question.options.map((option) => {
            const checked = draft.selectedOptionIds.includes(option.id);
            return (
              <label key={option.id} className="nrp-choice">
                <input
                  type={multi ? 'checkbox' : 'radio'}
                  name={`opt-${question.assessmentQuestionId}`}
                  checked={checked}
                  disabled={disabled}
                  onChange={() => {
                    const next = multi
                      ? checked
                        ? draft.selectedOptionIds.filter((id) => id !== option.id)
                        : [...draft.selectedOptionIds, option.id]
                      : [option.id];
                    onChange({ ...draft, selectedOptionIds: next });
                  }}
                />
                <span>
                  <strong>{option.label}.</strong> {option.text}
                </span>
              </label>
            );
          })
        )}
      </fieldset>
    );
  }

  const long = type === 'LONG_FORM' || type === 'SYSTEM_DESIGN';
  return (
    <div className="nrp-answer">
      <label className="nrp-visually-hidden" htmlFor={`text-${question.assessmentQuestionId}`}>
        Your answer
      </label>
      <textarea
        id={`text-${question.assessmentQuestionId}`}
        className="nrp-textarea"
        rows={long ? 16 : 8}
        maxLength={60000}
        value={draft.answerText}
        disabled={disabled}
        placeholder="Type your answer here."
        onChange={(event) =>
          onChange({ ...draft, answerText: event.target.value })
        }
      />
      <p className="nrp-text-muted nrp-text-small">
        {draft.answerText.length.toLocaleString()} / 60,000 characters
      </p>
    </div>
  );
}

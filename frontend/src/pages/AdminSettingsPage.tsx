import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import { listSettings, updateSetting } from '../services/adminService';
import { errorMessage } from '../utils/errors';

/**
 * Runtime settings.
 *
 * Non-editable settings are still shown, read-only: they describe decisions
 * the running code depends on, and hiding them would make the platform's
 * behaviour harder to explain, not safer. Secrets are never stored here.
 */
export default function AdminSettingsPage() {
  const queryClient = useQueryClient();
  const [drafts, setDrafts] = useState<Record<string, string>>({});
  const [savedKey, setSavedKey] = useState<string | null>(null);

  const settings = useQuery({
    queryKey: ['admin', 'settings'],
    queryFn: () => listSettings(),
  });

  const save = useMutation({
    mutationFn: ({ key, value }: { key: string; value: string }) =>
      updateSetting(key, value),
    onSuccess: (updated) => {
      setSavedKey(updated.key);
      setDrafts((current) => {
        const next = { ...current };
        delete next[updated.key];
        return next;
      });
      void queryClient.invalidateQueries({ queryKey: ['admin', 'settings'] });
    },
  });

  if (settings.isLoading) return <Spinner label="Loading settings" />;
  if (settings.isError) {
    return <Alert tone="error">{errorMessage(settings.error)}</Alert>;
  }

  const rows = [...(settings.data ?? [])].sort((a, b) =>
    a.key.localeCompare(b.key),
  );

  return (
    <section className="nrp-page nrp-stack">
      <h1>Settings</h1>
      <p className="nrp-text-muted">
        Values are validated against their declared type before they are
        stored. Secrets live in environment variables, never here.
      </p>

      {save.isError ? <Alert tone="error">{errorMessage(save.error)}</Alert> : null}
      {savedKey && !save.isError ? (
        <Alert tone="success">Saved {savedKey}.</Alert>
      ) : null}

      <table className="nrp-table">
        <caption className="nrp-visually-hidden">Runtime settings</caption>
        <thead>
          <tr>
            <th scope="col">Key</th>
            <th scope="col">Type</th>
            <th scope="col">Value</th>
            <th scope="col">
              <span className="nrp-visually-hidden">Actions</span>
            </th>
          </tr>
        </thead>
        <tbody>
          {rows.map((setting) => {
            const draft = drafts[setting.key];
            const value = draft ?? setting.value;
            const dirty = draft != null && draft !== setting.value;
            return (
              <tr key={setting.id}>
                <th scope="row">
                  {setting.key}
                  {setting.description ? (
                    <p className="nrp-text-muted nrp-text-small">
                      {setting.description}
                    </p>
                  ) : null}
                </th>
                <td>{setting.valueType}</td>
                <td>
                  <label
                    className="nrp-visually-hidden"
                    htmlFor={`setting-${setting.id}`}
                  >
                    {setting.key}
                  </label>
                  <input
                    id={`setting-${setting.id}`}
                    className="nrp-input"
                    value={value}
                    readOnly={!setting.editable}
                    disabled={!setting.editable}
                    onChange={(event) =>
                      setDrafts((current) => ({
                        ...current,
                        [setting.key]: event.target.value,
                      }))
                    }
                  />
                </td>
                <td>
                  {setting.editable ? (
                    <button
                      type="button"
                      className="nrp-button nrp-button--secondary"
                      disabled={!dirty || save.isPending}
                      onClick={() =>
                        save.mutate({ key: setting.key, value })
                      }
                    >
                      Save
                    </button>
                  ) : (
                    <span className="nrp-text-muted nrp-text-small">
                      Set at deploy time
                    </span>
                  )}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </section>
  );
}

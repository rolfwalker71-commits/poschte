// Die Seite hinter dem Einladungslink: zeigt je nach Gerät den Weg in die App. Sie löst nichts ein.
import { isIos } from './anmelden.js';

const code = location.hash.slice(1);
const kind = isIos ? 'iphone' : /Android/.test(navigator.userAgent) ? 'android' : 'computer';
document.getElementById(kind).hidden = false;

for (const button of document.querySelectorAll('.kopieren')) {
  button.addEventListener('click', async () => {
    try {
      await navigator.clipboard.writeText(location.href);
      button.textContent = 'Kopiert ✓';
    } catch {
      button.textContent = 'Kopieren nicht erlaubt: Adresse oben kopieren';
    }
  });
}

if (code) {
  document.getElementById('oeffnen').href = `poschte://join?server=${location.origin}#${code}`;
  document.getElementById('browser').href = `/#join=${code}`;
  const response = await fetch('/api/invites/preview', {
    method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ code }),
  });
  const preview = await response.json().catch(() => null);
  const text = document.getElementById('wozu');
  if (!response.ok) text.textContent = preview?.error?.message ?? 'Der Server antwortet nicht.';
  else if (preview.type === 'group') text.textContent = `Diese Einladung führt in die Gruppe «${preview.groupName}».`;
  else if (preview.type === 'device') text.textContent = 'Diese Einladung meldet ein weiteres Gerät an.';
  else text.textContent = 'Diese Einladung legt einen neuen Haushalt an.';
}

const fr = 'fr-FR';
export const day = (iso: string) => new Date(iso).toLocaleDateString(fr, { day: '2-digit' });
export const month = (iso: string) => new Date(iso).toLocaleDateString(fr, { month: 'short' }).replace('.', '');
export const full = (iso: string) =>
  new Date(iso).toLocaleString(fr, { weekday: 'short', day: 'numeric', month: 'long', year: 'numeric', hour: '2-digit', minute: '2-digit' });
export const mad = (n: number) => `${new Intl.NumberFormat(fr, { maximumFractionDigits: 2 }).format(n)} MAD`;

/** Message lisible pour une erreur HTTP (les statuts viennent des règles de sécurité du backend). */
export function httpMessage(err: { status?: number; error?: { message?: string } }): string {
  switch (err.status) {
    case 0: return 'Serveur injoignable (gateway arrêtée ?).';
    case 401: return 'Session expirée : reconnectez-vous.';
    case 403: return "Action refusée : vous n'avez pas le droit de faire cela.";
    case 404: return 'Introuvable.';
    case 409: return err.error?.message ?? 'Conflit (plus assez de places ?).';
    default: return err.error?.message ?? `Erreur ${err.status ?? ''}`.trim();
  }
}

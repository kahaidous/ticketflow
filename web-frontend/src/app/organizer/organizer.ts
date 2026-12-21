import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Api, EventDto } from '../api';
import { full, httpMessage, mad } from '../shared/format';

@Component({
  selector: 'app-organizer',
  imports: [FormsModule],
  templateUrl: './organizer.html',
  styleUrl: './organizer.scss',
})
export class Organizer {
  private api = inject(Api);
  mad = mad; full = full;

  events = signal<EventDto[]>([]);
  /** Dernier événement créé (pour proposer « Publier maintenant » juste sous le message). */
  justCreated = signal<EventDto | null>(null);
  message = signal<{ ok: boolean; text: string } | null>(null);

  // Formulaire de création
  title = ''; description = ''; venue = ''; price = 150; capacity = 100;
  startsAt = this.defaultDate();

  /** Minimum du sélecteur de date : maintenant (format AAAA-MM-JJTHH:mm, heure locale). */
  minDate = this.localInput(new Date());

  constructor() { this.load(); }

  /** Vrai si la date saisie est vide, invalide ou déjà passée : le bouton « Créer » est alors désactivé. */
  get pastDate(): boolean {
    const t = new Date(this.startsAt).getTime();
    return Number.isNaN(t) || t <= Date.now();
  }

  private localInput(d: Date): string {
    const p = (n: number) => String(n).padStart(2, '0');
    return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`;
  }

  /** Par défaut : dans 30 jours, à 20h (format attendu par <input type="datetime-local">). */
  private defaultDate(): string {
    const d = new Date(Date.now() + 30 * 24 * 3600 * 1000);
    d.setHours(20, 0, 0, 0);
    return this.localInput(d);
  }

  /** « Mes événements » : le catalogue public ne contient que les PUBLISHED, il ne montrerait jamais les brouillons. */
  load() { this.api.myEvents().subscribe({ next: l => this.events.set(l), error: err => this.message.set({ ok: false, text: httpMessage(err) }) }); }

  create() {
    if (this.pastDate) {   // le serveur refuse aussi (400), mais on évite l'aller-retour
      this.message.set({ ok: false, text: 'La date de l\'événement doit être dans le futur.' });
      return;
    }
    this.api.createEvent({
      title: this.title, description: this.description || '-', venue: this.venue,
      startsAt: new Date(this.startsAt).toISOString(), price: this.price, capacity: this.capacity,
    }).subscribe({
      next: e => {
        this.message.set({ ok: true, text: `« ${e.title} » est créé en brouillon : il n'est pas encore visible du public.` });
        this.justCreated.set(e);
        this.title = ''; this.description = ''; this.minDate = this.localInput(new Date()); this.load();
      },
      error: err => this.message.set({ ok: false, text: httpMessage(err) }),
    });
  }

  publish(e: EventDto) {
    this.api.publishEvent(e.id).subscribe({
      next: () => { this.message.set({ ok: true, text: `« ${e.title} » est publié : il apparaît maintenant sur l'accueil.` }); this.justCreated.set(null); this.load(); },
      error: err => this.message.set({ ok: false, text: httpMessage(err) }),   // 403 si ce n'est pas votre événement
    });
  }

  close(e: EventDto) {
    this.api.closeEvent(e.id).subscribe({
      next: () => { this.message.set({ ok: true, text: `« ${e.title} » est clos.` }); this.load(); },
      error: err => this.message.set({ ok: false, text: httpMessage(err) }),
    });
  }

  label(status: string) { return status === 'PUBLISHED' ? 'Publié' : status === 'CLOSED' ? 'Clos' : 'Brouillon'; }
  badge(status: string) { return status === 'PUBLISHED' ? 'ok' : status === 'CLOSED' ? 'bad' : 'warn'; }
}

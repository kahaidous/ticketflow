import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Api, EventDto } from '../api';
import { AuthService } from '../auth.service';
import { day, full, httpMessage, mad, month } from '../shared/format';

@Component({
  selector: 'app-home',
  imports: [FormsModule, RouterLink],
  templateUrl: './home.html',
  styleUrl: './home.scss',
})
export class Home {
  private api = inject(Api);
  auth = inject(AuthService);

  // Mise en forme (utilisée par le template)
  day = day; month = month; full = full; mad = mad;

  events = signal<EventDto[]>([]);
  loading = signal(true);
  loadError = signal('');

  // Recherche et filtres
  text = signal('');
  venue = signal('');           // '' = tous les lieux
  from = signal('');            // date AAAA-MM-JJ

  // Réservation en cours : id de l'événement ouvert + quantité
  openId = signal<number | null>(null);
  quantity = signal(1);
  message = signal<{ ok: boolean; text: string } | null>(null);

  /** Date du jour (AAAA-MM-JJ, heure locale) : minimum du filtre « À partir du ». */
  today = new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10);

  /** Seuls les événements publiés ET à venir sont proposés au public. */
  published = computed(() => this.events().filter(e => e.status === 'PUBLISHED' && new Date(e.startsAt).getTime() > Date.now()));
  venues = computed(() => [...new Set(this.published().map(e => e.venue))].sort());

  filtered = computed(() => {
    const t = this.text().trim().toLowerCase();
    const from = this.from();
    return this.published()
      .filter(e => !t || e.title.toLowerCase().includes(t) || e.venue.toLowerCase().includes(t))
      .filter(e => !this.venue() || e.venue === this.venue())
      .filter(e => !from || e.startsAt.slice(0, 10) >= from)
      .sort((a, b) => a.startsAt.localeCompare(b.startsAt));
  });

  constructor() {
    this.api.events().subscribe({
      next: list => { this.events.set(list); this.loading.set(false); },
      error: err => { this.loadError.set(httpMessage(err)); this.loading.set(false); },
    });
  }

  choose(e: EventDto) {
    if (!this.auth.authenticated()) { this.auth.login(); return; }
    this.openId.set(this.openId() === e.id ? null : e.id);
    this.quantity.set(1);
    this.message.set(null);
  }

  canBook(): boolean { return this.auth.hasRole('CUSTOMER'); }

  book(e: EventDto) {
    this.api.book(e.id, this.quantity()).subscribe({
      next: b => {
        this.message.set({ ok: true, text: `Réservation n°${b.id} créée (${b.status}). Payez-la dans « Mes réservations ».` });
        this.openId.set(null);
      },
      error: err => this.message.set({ ok: false, text: httpMessage(err) }),
    });
  }
}

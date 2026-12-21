import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Api, BookingDto } from '../api';
import { full, httpMessage, mad } from '../shared/format';

@Component({
  selector: 'app-my-bookings',
  imports: [FormsModule],
  templateUrl: './my-bookings.html',
  styleUrl: './my-bookings.scss',
})
export class MyBookings {
  private api = inject(Api);
  mad = mad; full = full;

  bookings = signal<BookingDto[]>([]);
  loading = signal(true);
  message = signal<{ ok: boolean; text: string } | null>(null);

  /** Carte de test : le prestataire de paiement simulé décide du résultat d'après ce jeton. */
  cardToken = 'tok_success';
  tokens = [
    { value: 'tok_success', label: 'Carte valide' },
    { value: 'tok_declined', label: 'Carte refusée' },
    { value: 'tok_insufficient_funds', label: 'Fonds insuffisants' },
  ];

  constructor() { this.load(); }

  load() {
    this.api.myBookings().subscribe({
      next: l => { this.bookings.set(l); this.loading.set(false); },
      error: err => { this.message.set({ ok: false, text: httpMessage(err) }); this.loading.set(false); },
    });
  }

  pay(id: number) {
    this.api.pay(id, this.cardToken).subscribe({
      next: b => { this.message.set({ ok: b.status === 'CONFIRMED', text: `Réservation n°${b.id} : ${b.status}` }); this.load(); },
      error: err => { this.message.set({ ok: false, text: httpMessage(err) }); this.load(); },
    });
  }

  cancel(id: number) {
    this.api.cancel(id).subscribe({
      next: () => { this.message.set({ ok: true, text: `Réservation n°${id} annulée.` }); this.load(); },
      error: err => this.message.set({ ok: false, text: httpMessage(err) }),
    });
  }

  badge(status: string) { return status === 'CONFIRMED' ? 'ok' : status === 'CANCELLED' ? 'bad' : 'warn'; }
}

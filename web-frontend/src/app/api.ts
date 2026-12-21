import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { APP } from './app-config';

export interface EventDto {
  id: number; title: string; description: string; venue: string; startsAt: string;
  price: number; capacity: number; status: 'DRAFT' | 'PUBLISHED' | 'CLOSED' | string;
}
export interface BookingDto {
  id: number; eventId: number; eventTitle: string; quantity: number; totalPrice: number;
  status: 'PENDING' | 'CONFIRMED' | 'CANCELLED' | string; createdAt: string;
}
export interface NotificationDto {
  id: number; type: string; bookingId: number; title: string; message: string; read: boolean; createdAt: string;
}
export interface NotificationPage { items: NotificationDto[]; page: number; size: number; totalElements: number; }
export interface NewEvent { title: string; description: string; venue: string; startsAt: string; price: number; capacity: number; }

/** Tous les appels passent par la gateway : http://localhost:8080/<service>/api/... */
@Injectable({ providedIn: 'root' })
export class Api {
  private http = inject(HttpClient);
  private ev = `${APP.gateway}/event-service/api/events`;
  private bk = `${APP.gateway}/booking-service/api/bookings`;
  private nt = `${APP.gateway}/notification-service/api/notifications`;

  events() { return this.http.get<EventDto[]>(this.ev); }                         // lecture publique (PUBLISHED seulement)
  myEvents() { return this.http.get<EventDto[]>(`${this.ev}/mine`); }             // ORGANIZER : les siens, brouillons inclus ; ADMIN : tous
  createEvent(e: NewEvent) { return this.http.post<EventDto>(this.ev, e); }       // ORGANIZER / ADMIN
  publishEvent(id: number) { return this.http.post<EventDto>(`${this.ev}/${id}/publish`, null); }
  closeEvent(id: number) { return this.http.post<EventDto>(`${this.ev}/${id}/close`, null); }

  myBookings() { return this.http.get<BookingDto[]>(this.bk); }                   // le serveur filtre sur le token
  /** customerId : champ historique encore exigé par l'API ; il n'est PLUS utilisé pour la sécurité. */
  book(eventId: number, quantity: number) {
    return this.http.post<BookingDto>(this.bk, { eventId, customerId: 1, quantity });
  }
  pay(id: number, cardToken: string) { return this.http.post<BookingDto>(`${this.bk}/${id}/pay`, { cardToken }); }
  cancel(id: number) { return this.http.post<BookingDto>(`${this.bk}/${id}/cancel`, null); }

  notifications() { return this.http.get<NotificationPage>(`${this.nt}?size=10`); }
  unread() { return this.http.get<{ unread: number }>(`${this.nt}/unread-count`); }
  readAll() { return this.http.post<{ marked: number }>(`${this.nt}/read-all`, null); }
}

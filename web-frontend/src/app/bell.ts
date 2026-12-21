import { Component, OnDestroy, effect, inject, signal } from '@angular/core';
import { fetchEventSource } from '@microsoft/fetch-event-source';
import { firstValueFrom } from 'rxjs';
import { OidcSecurityService } from 'angular-auth-oidc-client';
import { Api, NotificationDto } from './api';
import { APP } from './app-config';
import { AuthService } from './auth.service';

class FatalError extends Error {}

/**
 * Cloche de notifications. L'état de référence est TOUJOURS la liste du serveur ; le flux SSE n'est qu'un signal
 * qui dit "il y a du nouveau, recharge". EventSource ne peut pas envoyer l'en-tête Authorization : on utilise
 * fetch-event-source, qui envoie le token courant (déjà renouvelé).
 */
@Component({
  selector: 'app-bell',
  template: `
    <button class="bell" (click)="toggle()" aria-label="Notifications">
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.7 21a2 2 0 0 1-3.4 0"/></svg>
      @if (unread() > 0) { <span class="count">{{ unread() }}</span> }
    </button>
    @if (open()) {
      <div class="panel card">
        <div class="head">
          <b>Notifications</b>
          <button class="link" (click)="readAll()" [disabled]="unread() === 0">Tout marquer comme lu</button>
        </div>
        @for (n of items(); track n.id) {
          <div class="item" [class.unread]="!n.read">
            <b>{{ n.title }}</b>
            <span>{{ n.message }}</span>
          </div>
        } @empty { <div class="item">Aucune notification.</div> }
      </div>
    }`,
  styles: `
    :host { position: relative; display: inline-block; }
    .bell { position: relative; background: rgba(255,255,255,.14); color: #fff; border: 0; border-radius: 50%; width: 38px; height: 38px; cursor: pointer; display: grid; place-items: center; }
    .bell:hover { background: rgba(255,255,255,.25); }
    .count { position: absolute; top: -4px; right: -4px; background: #f43f5e; color: #fff; font-size: .7rem; font-weight: 800; min-width: 18px; height: 18px; border-radius: 9px; display: grid; place-items: center; padding: 0 4px; }
    .panel { position: absolute; right: 0; top: 46px; width: 340px; max-height: 420px; overflow: auto; color: var(--ink); z-index: 30; }
    .head { display: flex; justify-content: space-between; align-items: center; padding: .8rem 1rem; border-bottom: 1px solid var(--line); }
    .link { background: none; border: 0; color: var(--violet-700); font-weight: 700; cursor: pointer; font-size: .8rem; }
    .link:disabled { color: var(--muted); cursor: default; }
    .item { padding: .7rem 1rem; border-bottom: 1px solid var(--line); display: grid; gap: .1rem; font-size: .9rem; }
    .item.unread { background: var(--violet-50); }
    .item span { color: var(--muted); }
  `,
})
export class Bell implements OnDestroy {
  private api = inject(Api);
  private oidc = inject(OidcSecurityService);
  private auth = inject(AuthService);
  private stop?: AbortController;

  unread = signal(0);
  items = signal<NotificationDto[]>([]);
  open = signal(false);

  constructor() {
    // Connecté : on charge l'état et on ouvre le flux. Déconnecté : on ferme le flux.
    effect(() => {
      if (this.auth.authenticated()) { this.refresh(); this.connect(); } else { this.disconnect(); }
    });
  }

  toggle() { this.open.update(o => !o); if (this.open()) this.refresh(); }

  refresh() {
    this.api.unread().subscribe({ next: r => this.unread.set(r.unread), error: () => {} });
    this.api.notifications().subscribe({ next: p => this.items.set(p.items), error: () => {} });
  }

  readAll() { this.api.readAll().subscribe(() => this.refresh()); }

  private async connect() {
    this.disconnect();
    const controller = new AbortController();
    this.stop = controller;
    const token = await firstValueFrom(this.oidc.getAccessToken());
    fetchEventSource(`${APP.gateway}/notification-service/api/notifications/stream`, {
      headers: { Authorization: `Bearer ${token}` },
      signal: controller.signal,
      openWhenHidden: true,
      async onopen(res) {
        if (!res.ok) throw new FatalError(`stream ${res.status}`);   // 401/403 : inutile de réessayer
      },
      onmessage: msg => { if (msg.event === 'notification') this.refresh(); },
      onerror: err => { if (err instanceof FatalError) throw err; },  // sinon : la bibliothèque se reconnecte
    }).catch(() => { /* flux fermé : la liste reste la référence */ });
  }

  private disconnect() { this.stop?.abort(); this.stop = undefined; }

  ngOnDestroy() { this.disconnect(); }
}

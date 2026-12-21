import { Injectable, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { OidcSecurityService } from 'angular-auth-oidc-client';
import { map, switchMap } from 'rxjs';

/** Lit les rôles dans le payload d'un JWT (base64url -> JSON). Affichage uniquement : le backend fait la vraie sécurité. */
function rolesOf(token: string): string[] {
  if (!token) return [];
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    return JSON.parse(atob(payload)).realm_access?.roles ?? [];
  } catch {
    return [];
  }
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private oidc = inject(OidcSecurityService);

  /** Observable des rôles courants (utilisé aussi par les guards). */
  readonly roles$ = this.oidc.getAccessToken().pipe(map(rolesOf));

  readonly authenticated = toSignal(
    this.oidc.isAuthenticated$.pipe(map(r => r.isAuthenticated)), { initialValue: false });

  /** Se recalcule à chaque changement d'état d'authentification. */
  readonly roles = toSignal(
    this.oidc.isAuthenticated$.pipe(switchMap(() => this.roles$)), { initialValue: [] as string[] });

  readonly username = toSignal(
    this.oidc.userData$.pipe(map(r => (r.userData?.preferred_username as string | undefined) ?? '')),
    { initialValue: '' });

  hasRole(role: string): boolean { return this.roles().includes(role); }

  login(): void { this.oidc.authorize(); }              // redirige vers Keycloak
  logout(): void { this.oidc.logoff().subscribe(); }    // termine aussi la session Keycloak
}

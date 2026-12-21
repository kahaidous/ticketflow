import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { autoLoginPartialRoutesGuard } from 'angular-auth-oidc-client';
import { map } from 'rxjs';
import { AuthService } from './auth.service';

/** Non connecté : redirection vers Keycloak, puis retour sur la page demandée. */
export const authGuard: CanActivateFn = autoLoginPartialRoutesGuard;

/** Laisse passer si l'utilisateur a AU MOINS un des rôles, sinon page "accès refusé". */
export const roleGuard = (...wanted: string[]): CanActivateFn => () => {
  const router = inject(Router);
  return inject(AuthService).roles$.pipe(
    map(roles => wanted.some(r => roles.includes(r)) || router.parseUrl('/forbidden')));
};

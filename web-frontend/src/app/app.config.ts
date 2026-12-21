import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter } from '@angular/router';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { authInterceptor, LogLevel, provideAuth } from 'angular-auth-oidc-client';
import { routes } from './app.routes';
import { APP } from './app-config';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),

    // L'intercepteur ajoute "Authorization: Bearer ..." aux requêtes dont l'URL commence par une "secureRoute".
    provideHttpClient(withInterceptors([authInterceptor()])),

    provideAuth({
      config: {
        authority: APP.keycloak,                       // découverte : /.well-known/openid-configuration
        clientId: 'web-frontend',                      // client public créé par l'import du realm
        redirectUrl: window.location.origin,           // retour après la connexion
        postLogoutRedirectUri: window.location.origin, // retour après la déconnexion
        responseType: 'code',                          // Authorization Code (PKCE géré par la bibliothèque)
        scope: 'openid profile email',
        silentRenew: true,                             // renouvellement automatique
        useRefreshToken: true,                         // via le refresh token
        renewTimeBeforeTokenExpiresInSeconds: 30,      // 30 s avant l'expiration
        ignoreNonceAfterRefresh: true,                 // Keycloak n'envoie pas le nonce au refresh
        secureRoutes: [APP.gateway],                   // le token n'est envoyé QU'À la gateway
        logLevel: LogLevel.Warn,
      },
    }),
  ],
};

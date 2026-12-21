import { Component, inject, OnInit } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { OidcSecurityService } from 'angular-auth-oidc-client';
import { AuthService } from './auth.service';
import { Bell } from './bell';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Bell],
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App implements OnInit {
  private oidc = inject(OidcSecurityService);
  auth = inject(AuthService);
  year = new Date().getFullYear();

  ngOnInit(): void {
    // OBLIGATOIRE au démarrage : si l'URL contient ?code=..., la bibliothèque échange le code contre les tokens ;
    // sinon elle restaure la session déjà stockée.
    this.oidc.checkAuth().subscribe();
  }
}

import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-forbidden',
  imports: [RouterLink],
  template: `
    <section class="container section empty">
      <h1>Accès refusé</h1>
      <p>Votre rôle ne permet pas d'ouvrir cette page.</p>
      <a class="btn btn-primary" routerLink="/">Retour aux événements</a>
    </section>`,
})
export class Forbidden {}

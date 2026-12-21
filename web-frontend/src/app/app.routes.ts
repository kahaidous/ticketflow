import { Routes } from '@angular/router';
import { authGuard, roleGuard } from './guards';
import { Home } from './home/home';
import { MyBookings } from './bookings/my-bookings';
import { Organizer } from './organizer/organizer';
import { Forbidden } from './forbidden';

export const routes: Routes = [
  { path: '', component: Home },                                       // public : la lecture du catalogue est ouverte
  { path: 'my-bookings', component: MyBookings,
    canActivate: [authGuard, roleGuard('CUSTOMER')] },
  { path: 'organizer', component: Organizer,
    canActivate: [authGuard, roleGuard('ORGANIZER', 'ADMIN')] },
  { path: 'forbidden', component: Forbidden },
  { path: '**', redirectTo: '' },
];

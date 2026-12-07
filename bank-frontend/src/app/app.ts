import { Component, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

/** Application shell: navbar, routed page and footer. */
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  protected readonly menuOpen = signal(false);

  protected readonly links = [
    { path: '/', label: 'Dashboard', icon: 'bi-speedometer2', exact: true },
    { path: '/beneficiaries', label: 'Beneficiaries', icon: 'bi-people', exact: false },
    { path: '/transfers', label: 'Transfers', icon: 'bi-arrow-left-right', exact: false },
    { path: '/assistant', label: 'Assistant', icon: 'bi-robot', exact: false },
  ];

  protected toggleMenu(): void {
    this.menuOpen.update((open) => !open);
  }
}

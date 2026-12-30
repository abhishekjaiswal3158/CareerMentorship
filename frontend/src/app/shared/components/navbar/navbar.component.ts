import { Component, HostListener } from '@angular/core';
import { CommonModule } from '@angular/common';
import { IsActiveMatchOptions, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [CommonModule, RouterLink, RouterLinkActive],
  templateUrl: './navbar.component.html',
  styleUrl: './navbar.component.scss'
})
export class NavbarComponent {
  /** Marks only the link whose section is open; Home is marked when no section is open */
  readonly exactSection: IsActiveMatchOptions = { paths: 'exact', queryParams: 'ignored', fragment: 'exact', matrixParams: 'ignored' };
  isMobileMenuOpen = false;
  isUserMenuOpen = false;

  readonly account$ = this.authService.account$;
  readonly profile$ = this.authService.profile$;
  readonly authNotice$ = this.authService.authNotice$;

  constructor(private authService: AuthService) {}

  get initials(): string {
    return this.authService.getInitials();
  }

  get displayName(): string {
    return this.authService.getDisplayName();
  }

  toggleMobileMenu(): void {
    this.isMobileMenuOpen = !this.isMobileMenuOpen;
  }

  closeMobileMenu(): void {
    this.isMobileMenuOpen = false;
    this.isUserMenuOpen = false;
  }

  toggleUserMenu(event: Event): void {
    event.stopPropagation();
    this.isUserMenuOpen = !this.isUserMenuOpen;
  }

  @HostListener('document:click')
  onDocumentClick(): void {
    this.isUserMenuOpen = false;
  }

  login(): void {
    this.closeMobileMenu();
    this.authService.login();
  }

  logout(): void {
    this.closeMobileMenu();
    this.authService.logout();
  }

  dismissNotice(): void {
    this.authService.clearNotice();
  }
}

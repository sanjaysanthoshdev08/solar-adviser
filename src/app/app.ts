import { Component, OnInit, signal, computed, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from './auth.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './app.html',
  styleUrl: './app.scss'
})
export class App implements OnInit {
  title = 'Solar Adviser';

  readonly auth = inject(AuthService);

  // Sign in / Sign up form fields and status
  authName = '';
  authUsername = '';
  authPassword = '';
  authRemember = false;
  authInfo = signal<string | null>(null);
  authError = signal<string | null>(null);
  authBusy = signal<boolean>(false);

  ngOnInit() {
    this.auth.restoreSession();
  }

  // Core Hero Toggle State: selected (locked on click) and hovered (temporary hover preview)
  selectedMode = signal<'day' | 'night'>('day');
  hoveredMode = signal<'day' | 'night' | null>(null);

  // Active displayed mode (hover preview takes precedence if hovering; else reverts to selectedMode)
  currentMode = computed(() => this.hoveredMode() ?? this.selectedMode());

  // Navigation state: 'home' | 'about' | 'products' | 'solar-adviser' | 'contact'
  activeNav = signal<string>('home');
  mobileMenuOpen = signal<boolean>(false);

  // Auth Modals & Password Visibility
  authModalType = signal<'signin' | 'signup' | null>(null);
  showPassword = signal<boolean>(false);

  // Lock selected mode on click
  setMode(mode: 'day' | 'night') {
    this.selectedMode.set(mode);
  }

  // Set hover mode on mouseenter
  hoverMode(mode: 'day' | 'night') {
    this.hoveredMode.set(mode);
  }

  // Clear hover preview on mouseleave to revert to selectedMode
  clearHover() {
    this.hoveredMode.set(null);
  }


  // Toggle password visibility
  togglePasswordVisibility() {
    this.showPassword.update(v => !v);
  }

  // Navigation handler
  setActiveNav(item: string) {
    this.activeNav.set(item);
    this.mobileMenuOpen.set(false);
  }

  toggleMobileMenu() {
    this.mobileMenuOpen.update(v => !v);
  }

  openAuth(type: 'signin' | 'signup') {
    this.authModalType.set(type);
    this.showPassword.set(false);
    this.mobileMenuOpen.set(false);
    this.authError.set(null);
    this.authInfo.set(null);
    this.authPassword = '';
  }

  closeAuth() {
    this.authModalType.set(null);
    this.authError.set(null);
  }

  // Sends the Sign In / Sign Up form to the backend
  async submitAuth() {
    if (this.authBusy()) {
      return;
    }
    this.authError.set(null);
    this.authBusy.set(true);
    try {
      if (this.authModalType() === 'signup') {
        await this.auth.register(this.authName, this.authUsername, this.authPassword, this.authRemember);
      } else {
        await this.auth.login(this.authUsername, this.authPassword, this.authRemember);
      }
      this.authName = '';
      this.authUsername = '';
      this.authPassword = '';
      this.closeAuth();
    } catch (err) {
      this.authError.set(AuthService.messageFor(err));
    } finally {
      this.authBusy.set(false);
    }
  }

  // "Forget password?": there is no email on accounts yet, so a reset goes through the Contact page.
  showForgotPassword() {
    this.authError.set(null);
    this.authInfo.set('Forgot your password? Contact us from the Contact page and we will help you reset it.');
  }

  // "Need help?": go to the Contact page
  openHelp() {
    this.closeAuth();
    this.setActiveNav('contact');
  }

  async signOut() {
    this.mobileMenuOpen.set(false);
    await this.auth.logout();
  }
}




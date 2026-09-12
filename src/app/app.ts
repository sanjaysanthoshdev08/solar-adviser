import { Component, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './app.html',
  styleUrl: './app.scss'
})
export class App {
  title = 'Hykon Energy Systems';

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
  }

  closeAuth() {
    this.authModalType.set(null);
  }
}




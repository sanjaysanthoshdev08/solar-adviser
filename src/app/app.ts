import { Component, OnInit, signal, computed, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AuthService } from './auth.service';
import { ContactService } from './contact.service';
import { AdminService, ContactMessage, MessageStatus } from './admin.service';
import { Adviser } from './adviser/adviser';
import { Products } from './products/products';
import { ProductAdmin } from './products/product-admin';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, FormsModule, Adviser, Products, ProductAdmin],
  templateUrl: './app.html',
  styleUrl: './app.scss'
})
export class App implements OnInit {
  title = 'Solar Adviser';

  readonly auth = inject(AuthService);
  private readonly contact = inject(ContactService);
  private readonly admin = inject(AdminService);

  // Admin page: Contact page messages (only for ADMIN accounts)
  isAdmin = computed(() => this.auth.user()?.role === 'ADMIN');
  adminMessages = signal<ContactMessage[]>([]);
  adminStatus = signal<MessageStatus>('open');
  adminLoading = signal<boolean>(false);
  adminError = signal<string | null>(null);
  adminBusyId = signal<number | null>(null);
  adminTab = signal<'messages' | 'products'>('messages');

  // Contact page form fields and status
  contactName = '';
  contactPhone = '';
  contactEmail = '';
  contactMessage = '';
  contactBusy = signal<boolean>(false);
  contactError = signal<string | null>(null);
  contactSent = signal<boolean>(false);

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

  // Navigation state: 'home' | 'about' | 'products' | 'solar-adviser' | 'contact' | 'admin'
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
    // Signed in: fill in the name on the Contact form
    const user = this.auth.user();
    if (item === 'contact' && user && !this.contactName) {
      this.contactName = user.name;
    }
    if (item === 'admin') {
      this.loadAdminMessages();
    }
  }

  // Admin page: load the messages for the chosen tab (open / handled / all)
  async loadAdminMessages(status: MessageStatus = this.adminStatus()) {
    this.adminStatus.set(status);
    if (!this.isAdmin()) {
      return;
    }
    this.adminError.set(null);
    this.adminLoading.set(true);
    try {
      this.adminMessages.set(await this.admin.list(status));
    } catch (err) {
      this.adminError.set(AuthService.messageFor(err));
    } finally {
      this.adminLoading.set(false);
    }
  }

  // Admin page: mark a message as handled (replied to) or open again
  async toggleHandled(msg: ContactMessage) {
    this.adminError.set(null);
    this.adminBusyId.set(msg.id);
    try {
      const updated = await this.admin.setHandled(msg.id, !msg.handledAt);
      const status = this.adminStatus();
      const stillShown = status === 'all' || (status === 'handled') === !!updated.handledAt;
      this.adminMessages.update(list => stillShown
        ? list.map(m => m.id === msg.id ? updated : m)
        : list.filter(m => m.id !== msg.id));
    } catch (err) {
      this.adminError.set(AuthService.messageFor(err));
    } finally {
      this.adminBusyId.set(null);
    }
  }

  // Admin page: delete a message for good (asks first)
  async deleteMessage(msg: ContactMessage) {
    if (!confirm(`Delete the message from ${msg.name}? This cannot be undone.`)) {
      return;
    }
    this.adminError.set(null);
    this.adminBusyId.set(msg.id);
    try {
      await this.admin.delete(msg.id);
      this.adminMessages.update(list => list.filter(m => m.id !== msg.id));
    } catch (err) {
      this.adminError.set(AuthService.messageFor(err));
    } finally {
      this.adminBusyId.set(null);
    }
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

  // Sends the Contact page form to the backend
  async submitContact() {
    if (this.contactBusy()) {
      return;
    }
    this.contactError.set(null);
    this.contactBusy.set(true);
    try {
      await this.contact.send({
        name: this.contactName,
        phone: this.contactPhone,
        email: this.contactEmail,
        message: this.contactMessage,
      });
      this.contactSent.set(true);
      this.contactPhone = '';
      this.contactEmail = '';
      this.contactMessage = '';
    } catch (err) {
      this.contactError.set(AuthService.messageFor(err));
    } finally {
      this.contactBusy.set(false);
    }
  }

  // "Send another message" after a successful send
  newContactMessage() {
    this.contactSent.set(false);
  }

  // Solar Adviser "Talk to an adviser": open the Contact page with the advice summary as the message
  talkToAdviser(summary: string) {
    this.contactMessage = summary;
    this.contactSent.set(false);
    this.setActiveNav('contact');
    if (typeof window !== 'undefined') {
      window.scrollTo({ top: 0 });
    }
  }

  async signOut() {
    this.mobileMenuOpen.set(false);
    await this.auth.logout();
    this.adminMessages.set([]);
    if (this.activeNav() === 'admin') {
      this.activeNav.set('home');
    }
  }
}




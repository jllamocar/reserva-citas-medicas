import { Component, inject } from '@angular/core';
import { FormField, FormRoot } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { LoginForm } from '../pages/forms/login.form';
import { LoginStore } from '../store/login.store';

@Component({
  imports: [
    FormRoot,
    FormField,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressBarModule
  ],
  selector: 'app-login',
  styleUrl: './login.component.css',
  templateUrl: './login.component.html',
  providers: [LoginForm, LoginStore]
})
export class LoginComponent {

  protected readonly loginForm = inject(LoginForm);
  protected readonly loginStore = inject(LoginStore);

  login() {
    if (this.loginForm.isInvalid() || this.loginStore.$loggingIn()) return;

    const { username, password } = this.loginForm.value();
    this.loginStore.login(username, password);
  }
}

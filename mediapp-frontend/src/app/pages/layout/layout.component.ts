import { Component, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatDividerModule } from '@angular/material/divider';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatSidenavModule } from '@angular/material/sidenav';
import { MatToolbarModule } from '@angular/material/toolbar';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { MedibotComponent } from '../../shared/components/medibot/medibot.component';
import { MenuService } from '../../services/menu.service';
import { LoginService } from '../../services/login.service';

@Component({
  imports: [
    MatButtonModule,
    MedibotComponent,
    MatDividerModule,
    MatIconModule,
    MatMenuModule,
    MatSidenavModule,
    MatToolbarModule,
    RouterLinkActive,
    RouterLink,
    RouterOutlet

  ],
  selector: 'app-layout',
  styleUrl: './layout.component.css',
  templateUrl: './layout.component.html',
})
export class LayoutComponent {

  private readonly menuService = inject(MenuService);
  private readonly loginService = inject(LoginService);
  private readonly router = inject(Router);

  // El menu es dato: sale de menu x menu_role segun los roles del usuario (POST /v1/menus/user)
  protected readonly $menus = toSignal(this.menuService.getMenusByUser(), { initialValue: [] });

  // No espera la respuesta: la cookie ya se invalida en el servidor y quedarse en /pages seria peor
  logout() {
    this.loginService.logout().subscribe();
    this.router.navigate(['/login']);
  }
}

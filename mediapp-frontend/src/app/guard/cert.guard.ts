import { CanActivateFn } from '@angular/router';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { map } from 'rxjs';
import { Menu } from '../model/menu';
import { MenuService } from '../services/menu.service';

// Guard por menu: el menu del usuario ES su lista de permisos. Hoy esta INACTIVO (devuelve true):
// la proteccion de rutas es solo visual (la opcion no aparece en el sidenav, pero la URL escrita a mano funciona)
export const certGuard: CanActivateFn = (route, state) => {
    return true;

     //Version completa: descomentar para activarla. Cuesta una llamada a /v1/menus/user por navegacion
     const menuService = inject(MenuService);
     const router = inject(Router);
    
     return menuService.getMenusByUser().pipe(
         map((data: Menu[]) => {
             const hasAccess = data.some(menu => state.url.startsWith(menu.url));
             if (!hasAccess) { router.navigate(['/pages/not-403']); return false; }
             return true;
         })
     );
};

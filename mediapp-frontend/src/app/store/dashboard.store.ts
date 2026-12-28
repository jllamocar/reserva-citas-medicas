import { httpResource } from '@angular/common/http';
import { computed, inject, Service } from '@angular/core';
import { UserInfo } from '../model/login';
import { LoginService } from '../services/login.service';

// Lectura simple: httpResource basta, defaultValue cubre el caso en que la llamada falle
@Service({ autoProvided: false })
export class DashboardStore {
  private readonly loginService = inject(LoginService);

  readonly userInfoResource = httpResource<UserInfo>(
    () => this.loginService.userInfoUrl,
    { defaultValue: { username: '' } },
  );

  readonly $username = computed(() => this.userInfoResource.value().username);
}

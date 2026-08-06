import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';

import { AuthService } from '../../../../core/services/auth.service';
import { Badge } from '../../../../shared/ui/badge/badge';

@Component({
  selector: 'app-admin-layout',
  imports: [Badge, RouterLink, RouterLinkActive, RouterOutlet, TranslatePipe],
  templateUrl: './admin-layout.html',
  styleUrl: './admin-layout.css',
})
export class AdminLayout {
  private readonly authService = inject(AuthService);

  readonly currentUser = this.authService.currentUser;
}

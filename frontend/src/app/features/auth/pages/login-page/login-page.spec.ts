import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { TranslateModule } from '@ngx-translate/core';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';

import { AuthService } from '../../../../core/services/auth.service';
import { LoginPage } from './login-page';

describe('LoginPage', () => {
  let authService: {
    login: ReturnType<typeof vi.fn>;
  };
  let router: Router;

  beforeEach(async () => {
    authService = {
      login: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [LoginPage, TranslateModule.forRoot()],
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: authService,
        },
        {
          provide: ActivatedRoute,
          useValue: {
            snapshot: {
              queryParamMap: convertToParamMap({}),
            },
          },
        },
      ],
    }).compileComponents();

    router = TestBed.inject(Router);
    vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
  });

  it('does not call login while the form is invalid', () => {
    const fixture = TestBed.createComponent(LoginPage);
    const component = fixture.componentInstance;

    component.submit();

    expect(authService.login).not.toHaveBeenCalled();
    expect(component.form.controls.email.touched).toBe(true);
    expect(component.form.controls.password.touched).toBe(true);
  });

  it('shows backend error messages when login fails', () => {
    authService.login.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 401,
            error: { message: 'Invalid credentials' },
          }),
      ),
    );

    const fixture = TestBed.createComponent(LoginPage);
    const component = fixture.componentInstance;
    component.form.setValue({
      email: 'demo@nextapply.app',
      password: 'bad-password',
    });

    component.submit();

    expect(component.errorMessage()).toBe('Invalid credentials');
  });

  it('navigates to the profile page when login succeeds', () => {
    authService.login.mockReturnValue(
      of({
        accessToken: 'access',
        refreshToken: 'refresh',
        user: {
          id: 'user-id',
          firstName: 'Demo',
          lastName: 'Candidate',
          email: 'demo@nextapply.app',
          emailVerified: true,
        },
      }),
    );

    const fixture = TestBed.createComponent(LoginPage);
    const component = fixture.componentInstance;
    component.form.setValue({
      email: 'demo@nextapply.app',
      password: 'good-password',
    });

    component.submit();

    expect(router.navigateByUrl).toHaveBeenCalledWith('/profile');
  });
});

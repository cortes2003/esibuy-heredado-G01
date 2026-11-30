import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { App } from './app';
import { routes } from './app.routes';
import { Capacitor } from '@capacitor/core';
import { AuthService } from './core/auth.service';

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      // La cabecera usa AuthService, que necesita HttpClient (aquí sin red real).
      providers: [provideRouter(routes), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
  });

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    const app = fixture.componentInstance;
    expect(app).toBeTruthy();
  });

  it('should render title', async () => {
    const fixture = TestBed.createComponent(App);
    // El h1 vive en la Home enrutada; hay que completar la navegación inicial. La portada pasa por sinAdminGuard,
    // que pregunta por la sesión: se responde 401 (visitante sin sesión) para que la navegación termine.
    const navegacion = TestBed.inject(Router).navigateByUrl('/');
    await new Promise((resolver) => setTimeout(resolver));
    TestBed.inject(HttpTestingController)
      .expectOne((peticion) => peticion.url.endsWith('/api/auth/me'))
      .flush(null, { status: 401, statusText: 'Unauthorized' });
    await navegacion;
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('h1')?.textContent).toContain('Descubre mejor');
  });
  for (const rol of ['CLIENTE', 'PREMIUM']) {
    it(`CP-RCM Home visible con sesión ${rol} y enlace Inicio`, async () => {
      const fixture = TestBed.createComponent(App);
      fixture.detectChanges();
      const router = TestBed.inject(Router);
      const http = TestBed.inject(HttpTestingController);
      const navegacion = router.navigateByUrl('/');
      await new Promise(resolve => setTimeout(resolve));
      http.expectOne(r => r.url.endsWith('/api/auth/me')).flush({ id: 'u1', nombre: 'Ana', email: 'a@example.test', rol });
      await navegacion;
      fixture.detectChanges();
      await fixture.whenStable();
      expect(fixture.nativeElement.textContent).toContain('Recomendados para ti');
      const enlaces = Array.from(fixture.nativeElement.querySelectorAll('a')) as HTMLAnchorElement[];
      const inicio = enlaces.find(a => a.textContent?.trim() === 'Inicio');
      expect(inicio?.getAttribute('href')).toBe('/');
      expect(inicio?.nextElementSibling?.textContent).toContain('Catálogo');
      await router.navigateByUrl('/login');
      fixture.detectChanges();
      inicio?.click();
      await fixture.whenStable();
      fixture.detectChanges();
      expect(router.url).toBe('/');
      expect(fixture.nativeElement.textContent).toContain('Recomendados para ti');
      expect(fixture.nativeElement.querySelector('app-home main')).not.toBeNull();
      http.match(() => true).filter(r => !r.cancelled).forEach(r => r.flush(r.request.url.endsWith('/ids') || r.request.url.endsWith('/recomendaciones') ? [] : {}));
    });
  }

  describe('HU-11 - aviso de roles en Android', () => {
    afterEach(() => {
      vi.restoreAllMocks();
    });

    for (const rol of ['VENDEDOR', 'ADMIN'] as const) {
      it(`muestra el aviso de usar la web para ${rol}`, async () => {
        vi.spyOn(Capacitor, 'isNativePlatform').mockReturnValue(true);
        vi.spyOn(Capacitor, 'getPlatform').mockReturnValue('android');

        const fixture = TestBed.createComponent(App);
        const auth = TestBed.inject(AuthService);
        const http = TestBed.inject(HttpTestingController);

        const restauracion = auth.restaurarSesion();

        http.expectOne(
          peticion => peticion.url.endsWith('/api/auth/me')
        ).flush({
          id: 'usuario-prueba',
          email: 'prueba@example.test',
          nombre: 'Usuario de prueba',
          rol,
        });

        await restauracion;
        fixture.detectChanges();

        const elemento = fixture.nativeElement as HTMLElement;
        const aviso = elemento.querySelector('.aviso-android-rol');

        expect(aviso).not.toBeNull();
        expect(aviso?.textContent).toContain(
          'Utiliza la versión web de ESIBuy'
        );
        expect(elemento.querySelector('.nav-android')).toBeNull();
      });
    }
  });


});

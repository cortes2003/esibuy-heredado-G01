import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';

import { App } from '../../app';
import { routes } from '../../app.routes';
import { AuthService, Usuario } from '../../core/auth.service';

const RUTA = '/vendedor/estadisticas';
const API = 'http://localhost:8080/api' + RUTA;

describe('CP-EST-12 / CP-EST-13 · Navegación de estadísticas', () => {
  const usuario = signal<Usuario | null>(null);

  beforeEach(() => {
    usuario.set(null);
    TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideRouter(routes),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { usuario, restaurarSesion: async () => undefined } },
      ],
    });
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  it('abre el selector desde el menú y permite ir a ventas y valoraciones y volver', async () => {
    usuario.set({ id: 'v1', nombre: 'Tienda', email: 'tienda@example.test', rol: 'VENDEDOR' });
    const fixture = TestBed.createComponent(App);
    const pantalla = fixture.nativeElement as HTMLElement;
    const router = TestBed.inject(Router);
    const http = TestBed.inject(HttpTestingController);
    const pulsar = async (selector: string) => {
      const enlace = pantalla.querySelector<HTMLAnchorElement>(selector);
      expect(enlace).not.toBeNull();
      enlace!.click();
      await fixture.whenStable();
      fixture.detectChanges();
    };

    fixture.detectChanges();
    await pulsar(`header a[href="${RUTA}"]`);
    expect(router.url).toBe(RUTA);
    expect(pantalla.querySelector('h1')?.textContent).toContain('Estadísticas de mis productos');
    http.expectNone((peticion) => peticion.url.startsWith(API));

    const tarjetas = pantalla.querySelectorAll<HTMLAnchorElement>(
      'nav[aria-label="Tipos de estadísticas"] a',
    );
    expect(tarjetas).toHaveLength(2);
    expect(tarjetas[0].textContent).toContain('Ver estadísticas de productos vendidos');
    expect(tarjetas[1].textContent).toContain('Ver estadísticas de productos valorados');
    expect(tarjetas[0].textContent).toContain(
      'Descubre cuáles son tus productos más y menos vendidos',
    );
    expect(tarjetas[1].textContent).toContain(
      'Consulta tus productos mejor y peor valorados por los clientes',
    );
    for (const tarjeta of tarjetas) {
      tarjeta.focus();
      expect(document.activeElement).toBe(tarjeta);
      expect(tarjeta.tabIndex).toBe(0);
    }

    await pulsar(`app-selector-estadisticas a[href="${RUTA}/productos-vendidos"]`);
    expect(router.url).toBe(RUTA + '/productos-vendidos');
    http.expectOne({ method: 'GET', url: API + '/productos-vendidos' }).flush({
      masVendidos: [],
      menosVendidos: [],
    });
    fixture.detectChanges();
    expect(pantalla.textContent).toContain('Todavía no tienes ventas registradas');
    await pulsar(`app-estadisticas-vendedor a[href="${RUTA}"]`);
    expect(router.url).toBe(RUTA);

    await pulsar(`app-selector-estadisticas a[href="${RUTA}/valoraciones"]`);
    expect(router.url).toBe(RUTA + '/valoraciones');
    expect(pantalla.querySelector('h1')?.textContent).toContain('Estadísticas de valoraciones');
    expect(pantalla.querySelector('[aria-live="polite"][aria-atomic="true"]')?.textContent).toContain('Cargando');
    http.expectOne({ method: 'GET', url: API + '/valoraciones' }).flush({
      mejorValorados: [],
      peorValorados: [],
      mediaGlobal: null,
      totalValoraciones: 0,
      productosValorados: 0,
    });
    fixture.detectChanges();
    expect(pantalla.querySelector('[aria-live="polite"][aria-atomic="true"]')?.textContent).toContain(
      'Todavía no tienes productos valorados',
    );
    expect(pantalla.querySelector('.grafico')).toBeNull();
    await pulsar(`app-estadisticas-valoraciones a[href="${RUTA}"]`);
    expect(router.url).toBe(RUTA);
  });

  it('redirige a login al abrir las valoraciones sin sesión', async () => {
    const router = TestBed.inject(Router);
    await router.navigateByUrl(RUTA + '/valoraciones');
    expect(router.url).toBe('/login');
    TestBed.inject(HttpTestingController).expectNone(API + '/valoraciones');
  });

  it.each(['CLIENTE', 'PREMIUM', 'ADMIN'] as const)(
    'impide el acceso directo a la sección al rol %s',
    async (rol) => {
      usuario.set({ id: 'u1', nombre: 'Usuario', email: 'usuario@example.test', rol });
      const router = TestBed.inject(Router);
      for (const ruta of [RUTA, RUTA + '/productos-vendidos', RUTA + '/valoraciones']) {
        await router.navigateByUrl(ruta);
        expect(router.url).toBe('/');
      }
      TestBed.inject(HttpTestingController).expectNone((peticion) => peticion.url.startsWith(API));
    },
  );
});

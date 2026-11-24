import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { Recomendaciones } from './recomendaciones';
import { AuthService, Usuario } from '../../core/auth.service';
import { FavoritosService } from '../../cliente/favoritos.service';
import { portadaGuard } from '../../core/rol.guard';
import { Router } from '@angular/router';

const producto = { id: 'p1', nombre: 'Lámpara', imagen: null, categorias: [], precio: 10, precioFinal: 10,
  soloPremium: false, disponibilidad: 'AGOTADO', valoracionMedia: null, numeroValoraciones: 0, nombreTienda: null };

describe('CP-RCM recomendaciones y portada', () => {
  const usuario = signal<Usuario | null>(null);
  beforeEach(() => {
    usuario.set(null);
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
      { provide: AuthService, useValue: { usuario, restaurarSesion: vi.fn() } },
      { provide: FavoritosService, useValue: { cargarIds: vi.fn(), ids: signal(new Set()) } },
    ] });
  });
  afterEach(() => TestBed.inject(HttpTestingController).verify());
  it('CP-RCM-11 visitante navega a login sin cargar acciones privadas', async () => {
    const fixture = TestBed.createComponent(Recomendaciones);
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Cargando recomendaciones');
    TestBed.inject(HttpTestingController).expectOne('http://localhost:8080/api/public/recomendaciones').flush([producto]);
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('a.enlace-ficha').getAttribute('href')).toBe('/login');
    expect(fixture.nativeElement.querySelector('app-boton-favorito')).toBeNull();
    expect(fixture.nativeElement.textContent).toContain('Lámpara');
  });
  it('CP-RCM-12 errores, reintento y resultado vacío', async () => {
    const fixture = TestBed.createComponent(Recomendaciones); fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:8080/api/public/recomendaciones').flush({}, { status: 500, statusText: 'Error' });
    await fixture.whenStable();
    fixture.nativeElement.querySelector('button').click(); fixture.detectChanges();
    http.expectOne('http://localhost:8080/api/public/recomendaciones').flush([]);
    await fixture.whenStable();
    expect(fixture.nativeElement.textContent).toContain('Todavía no hay productos');
  });
  it('CP-RCM-13 cliente usa endpoint privado y la ficha existente', async () => {
    usuario.set({ id: 'u1', nombre: 'Prueba', email: 'p@example.test', rol: 'CLIENTE' });
    const fixture = TestBed.createComponent(Recomendaciones); fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne('http://localhost:8080/api/cliente/recomendaciones').flush([producto]);
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('a.enlace-ficha').getAttribute('href')).toBe('/cliente/productos/p1');
    // El menú de listas puede consultar sus opciones al renderizarse.
    http.match(r => r.url.includes('/listas')).forEach(r => r.flush([]));
  });
  for (const rol of ['CLIENTE', 'PREMIUM', 'VENDEDOR', 'ADMIN'] as const) {
    it(`CP-RCM-14 portada conserva la ruta de ${rol}`, async () => {
      usuario.set({ id: 'u1', nombre: 'Prueba', email: 'p@example.test', rol });
      const resultado = await TestBed.runInInjectionContext(() => portadaGuard({} as never, {} as never));
      if (rol === 'VENDEDOR') expect(TestBed.inject(Router).serializeUrl(resultado as never)).toBe('/vendedor/productos');
      else expect(resultado).toBe(true);
    });
  }
});

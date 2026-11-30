import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';

import { App } from '../../app';
import { routes } from '../../app.routes';
import { apiInterceptor } from '../../core/api.interceptor';
import { AuthService } from '../../core/auth.service';
import { EstadisticasAdmin } from './estadisticas-admin';
import { RankingsAdmin } from './estadisticas-admin.service';

const url = 'http://localhost:8080/api/admin/estadisticas';
const vacio: RankingsAdmin = {
  ventas: { productosMasVendidos: [] },
  valoraciones: { productosMejorValorados: [] },
  vendedores: { vendedoresMejorValorados: [] },
};
const rankings: RankingsAdmin = {
  ventas: { productosMasVendidos: [
    { idProducto: 'p1', nombre: 'Teclado', nombreVendedor: 'Tienda A', unidadesVendidas: 30 },
    { idProducto: 'p2', nombre: 'Monitor', nombreVendedor: 'Tienda B', unidadesVendidas: 15 },
  ] },
  valoraciones: { productosMejorValorados: [
    { idProducto: 'p2', nombre: 'Monitor', media: 4.5, numeroValoraciones: 8 },
  ] },
  vendedores: { vendedoresMejorValorados: [
    { idVendedor: 'v2', nombre: 'Tienda B', media: 4.25 },
  ] },
};

describe('Estadísticas de administración · CP-EST-18', () => {
  beforeEach(() => TestBed.configureTestingModule({
    imports: [EstadisticasAdmin, App],
    providers: [
      provideRouter(routes),
      provideHttpClient(withInterceptors([apiInterceptor])),
      provideHttpClientTesting(),
    ],
  }));

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  it('muestra la carga, las tarjetas, las tablas y los tres gráficos con una sola consulta', () => {
    const fixture = TestBed.createComponent(EstadisticasAdmin);
    const pagina: HTMLElement = fixture.nativeElement;
    fixture.detectChanges();
    expect(pagina.querySelector('[aria-live="polite"][aria-atomic="true"]')?.textContent).toContain('Cargando');

    const http = TestBed.inject(HttpTestingController);
    const peticion = http.expectOne({ method: 'GET', url });
    expect(peticion.request.withCredentials).toBe(true);
    peticion.flush(rankings);
    fixture.detectChanges();

    const tarjetas = Array.from(pagina.querySelectorAll('.resumen dd'), (e) => e.textContent);
    expect(tarjetas).toHaveLength(3);
    expect(tarjetas[0]).toMatch(/Teclado.*Tienda A\s*30 unidades vendidas/s);
    expect(tarjetas[1]).toMatch(/Monitor\s*4,5 \/ 5.*8 valoraciones/s);
    expect(tarjetas[2]).toContain('4,25 / 5');
    const tablas = pagina.querySelectorAll('table');
    expect(tablas).toHaveLength(3);
    expect(tablas[0].querySelectorAll('tbody tr')).toHaveLength(2);
    expect(tablas[0].querySelector('tbody tr')?.textContent).toMatch(/Teclado.*Tienda A.*30/s);
    expect(tablas[1].querySelector('tbody tr')?.textContent).toMatch(/Monitor.*4,5.*8/s);
    expect(tablas[2].querySelector('tbody tr')?.textContent).toMatch(/Tienda B.*4,25/s);

    const botones = pagina.querySelectorAll<HTMLButtonElement>('.selector button');
    expect(botones).toHaveLength(3);
    const valores = ['30', '4,5', '4,25'];
    for (const [i, boton] of botones.entries()) {
      boton.click();
      fixture.detectChanges();
      expect(boton.getAttribute('aria-pressed')).toBe('true');
      expect(pagina.querySelector('.barras .valor-barra')?.textContent?.trim()).toBe(valores[i]);
    }
    http.expectNone(url);
  });

  it('conserva las ventas cuando los otros bloques están vacíos', () => {
    const fixture = TestBed.createComponent(EstadisticasAdmin);
    fixture.detectChanges();
    TestBed.inject(HttpTestingController).expectOne(url).flush({ ...vacio, ventas: rankings.ventas });
    fixture.detectChanges();
    const pagina: HTMLElement = fixture.nativeElement;
    expect(pagina.querySelector('.clasificacion.ventas')?.textContent).toContain('Teclado');
    expect(pagina.querySelector('.clasificacion.valoraciones')?.textContent).toContain('Todavía no existen');
    const botones = pagina.querySelectorAll<HTMLButtonElement>('.selector button');
    botones[2].click();
    fixture.detectChanges();
    expect(pagina.querySelector('.grafico [aria-live="polite"][aria-atomic="true"]')?.textContent).toContain('No hay vendedores');
  });

  it('muestra errores comprensibles y permite reintentar', () => {
    const fixture = TestBed.createComponent(EstadisticasAdmin);
    const pagina: HTMLElement = fixture.nativeElement;
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    http.expectOne(url).flush({ mensaje: 'Detalle interno' }, { status: 500, statusText: 'Error' });
    fixture.detectChanges();
    expect(pagina.querySelector('[role="alert"]')?.textContent).toContain('No se han podido cargar');
    expect(pagina.textContent).not.toContain('Detalle interno');
    pagina.querySelector<HTMLButtonElement>('.estado-pantalla button')?.click();
    fixture.detectChanges();
    expect(pagina.querySelector('[aria-live="polite"][aria-atomic="true"]')?.textContent).toContain('Cargando');
    http.expectOne(url).flush(null, { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();
    expect(pagina.querySelector('[role="alert"]')?.textContent).toContain('No tienes permiso');
  });

  it('abre el dashboard desde ambos menús ADMIN y oculta el enlace a un vendedor', async () => {
    const rol = signal<'ADMIN' | 'VENDEDOR'>('ADMIN');
    TestBed.overrideProvider(AuthService, { useValue: {
      usuario: () => ({ id: 'usuario', nombre: 'Usuario', rol: rol() }),
    } });
    const fixture = TestBed.createComponent(App);
    const pagina: HTMLElement = fixture.nativeElement;
    fixture.componentInstance.alternarMenu();
    fixture.detectChanges();

    const enlaces = pagina.querySelectorAll<HTMLAnchorElement>('a[href="/admin/estadisticas"]');
    expect(enlaces).toHaveLength(2);
    enlaces[1].click();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(TestBed.inject(Router).url).toBe('/admin/estadisticas');
    expect(fixture.componentInstance.menuAbierto()).toBe(false);
    TestBed.inject(HttpTestingController).expectOne(url).flush(vacio);
    fixture.detectChanges();
    expect(pagina.querySelector('h1')?.textContent).toContain('Estadísticas de la plataforma');

    rol.set('VENDEDOR');
    fixture.detectChanges();
    expect(pagina.querySelector('a[href="/admin/estadisticas"]')).toBeNull();
    expect(pagina.querySelector('a[href="/vendedor/estadisticas"]')).not.toBeNull();
  });

  it('mantiene las diez posiciones y el orden del servidor en las tres tablas', () => {
    const fixture = TestBed.createComponent(EstadisticasAdmin);
    fixture.detectChanges();
    const posiciones = Array.from({ length: 10 }, (_, i) => 10 - i);
    const datos: RankingsAdmin = {
      ventas: { productosMasVendidos: posiciones.map((n) => ({
        idProducto: `p${n}`, nombre: `Producto ${n}`, nombreVendedor: `Tienda ${n}`, unidadesVendidas: n,
      })) },
      valoraciones: { productosMejorValorados: posiciones.map((n) => ({
        idProducto: `p${n}`, nombre: `Producto ${n}`, media: 4.5, numeroValoraciones: n,
      })) },
      vendedores: { vendedoresMejorValorados: posiciones.map((n) => ({
        idVendedor: `v${n}`, nombre: `Tienda ${n}`, media: 4.5,
      })) },
    };
    TestBed.inject(HttpTestingController).expectOne(url).flush(datos);
    fixture.detectChanges();

    const pagina: HTMLElement = fixture.nativeElement;
    const tablas = pagina.querySelectorAll('table');
    expect(tablas).toHaveLength(3);
    for (const [indice, tabla] of tablas.entries()) {
      const filas = Array.from(tabla.querySelectorAll<HTMLTableRowElement>('tbody tr'));
      expect(filas.map((fila) => fila.cells[0].textContent?.trim())).toEqual(
        posiciones.map((_, i) => String(i + 1)),
      );
      const prefijo = indice === 2 ? 'Tienda' : 'Producto';
      expect(filas.map((fila) => fila.cells[1].textContent?.trim())).toEqual(
        posiciones.map((n) => `${prefijo} ${n}`),
      );
    }
  });

  it.each([
    ['VENDEDOR', '/vendedor/productos'],
    ['CLIENTE', '/'],
    [null, '/login'],
  ] as const)('deniega el acceso directo con sesión %s', async (rol, destino) => {
    TestBed.overrideProvider(AuthService, { useValue: {
      usuario: () => rol ? { id: 'usuario', nombre: 'Usuario', rol } : null,
      restaurarSesion: async () => undefined,
    } });
    const router = TestBed.inject(Router);
    await router.navigateByUrl('/admin/estadisticas');

    expect(router.url).toBe(destino);
    TestBed.inject(HttpTestingController).expectNone(url);
  });
});

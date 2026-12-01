import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { provideRouter } from '@angular/router';

import { EstadisticasVendedor } from './estadisticas-vendedor';

const URL = 'http://localhost:8080/api/vendedor/estadisticas/productos-vendidos';

describe('EstadisticasVendedor', () => {
  let fixture: ComponentFixture<EstadisticasVendedor>;
  let pantalla: HTMLElement;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [EstadisticasVendedor],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    fixture = TestBed.createComponent(EstadisticasVendedor);
    pantalla = fixture.nativeElement;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('muestra la carga y respeta el orden de las dos listas que devuelve el GET', () => {
    expect(pantalla.querySelector('[aria-live="polite"][aria-atomic="true"]')?.textContent).toContain('Cargando');
    const productos = Array.from({ length: 10 }, (_, i) => ({
      idProducto: String(i + 1),
      nombre: 'Producto ' + (i + 1),
      unidadesVendidas: i + 1,
    }));
    http.expectOne({ method: 'GET', url: URL }).flush({
      masVendidos: [...productos].reverse(),
      menosVendidos: productos,
    });
    fixture.detectChanges();

    const tablas = Array.from(pantalla.querySelectorAll('table'));
    expect(tablas.map((tabla) => tabla.caption?.textContent?.trim())).toEqual([
      'Productos más vendidos',
      'Productos menos vendidos',
    ]);
    const unidades = tablas.map((tabla) =>
      Array.from(tabla.querySelectorAll('tbody tr'), (fila) => Number(fila.lastElementChild?.textContent)),
    );
    expect(unidades).toEqual([[10, 9, 8, 7, 6, 5, 4, 3, 2, 1], [1, 2, 3, 4, 5, 6, 7, 8, 9, 10]]);
    expect(tablas[0].querySelector('tbody th[scope="row"]')?.textContent).toContain('Producto 10');
  });

  it('alterna el gráfico sin cambiar su escala ni las tablas', () => {
    http.expectOne(URL).flush({
      masVendidos: [{ idProducto: '1', nombre: 'Producto A', unidadesVendidas: 20 }],
      menosVendidos: [{ idProducto: '2', nombre: 'Producto B', unidadesVendidas: 5 }],
    });
    fixture.detectChanges();

    expect(pantalla.querySelectorAll('table')).toHaveLength(2);
    const grafico = pantalla.querySelector('.grafico')!;
    expect(grafico.querySelector('.nombre-barra')?.textContent).toBe('Producto A');
    expect(grafico.querySelector<HTMLElement>('.pista span')?.style.width).toBe('100%');
    expect(pantalla.querySelector('.resumen dd')?.textContent?.trim()).toBe('20');

    const menosVendidos = grafico.querySelectorAll('button')[1];
    menosVendidos.click();
    fixture.detectChanges();

    expect(menosVendidos.getAttribute('aria-pressed')).toBe('true');
    expect(grafico.querySelector('.nombre-barra')?.textContent).toBe('Producto B');
    expect(grafico.querySelector<HTMLElement>('.pista span')?.style.width).toBe('25%');
    expect(pantalla.querySelectorAll('table')).toHaveLength(2);
  });

  it('muestra el estado vacío cuando ambas listas están vacías', () => {
    http.expectOne(URL).flush({ masVendidos: [], menosVendidos: [] });
    fixture.detectChanges();

    expect(pantalla.querySelector('[aria-live="polite"][aria-atomic="true"]')?.textContent).toContain(
      'Todavía no tienes ventas registradas.',
    );
    expect(pantalla.querySelector('table')).toBeNull();
  });

  it('muestra cero unidades en la tabla y el gráfico cuando el catálogo aún no tiene ventas', () => {
    http.expectOne(URL).flush({
      masVendidos: [],
      menosVendidos: [{ idProducto: '1', nombre: 'Producto sin ventas', unidadesVendidas: 0 }],
    });
    fixture.detectChanges();

    expect(pantalla.querySelector('[aria-live="polite"][aria-atomic="true"]')?.textContent).toContain('no tienes ventas');
    const tablas = pantalla.querySelectorAll('table');
    expect(tablas[1].querySelector('tbody tr')?.textContent).toContain('Producto sin ventas');
    expect(tablas[1].querySelector('.unidades')?.textContent?.trim()).toBe('0');
    expect(pantalla.querySelector('.valor-barra')?.textContent?.trim()).toBe('0');
    expect(pantalla.querySelector<HTMLElement>('.pista span')?.style.width).toBe('0%');
  });

  it('muestra el error y permite reintentar la consulta', () => {
    http.expectOne(URL).flush(null, { status: 500, statusText: 'Internal Server Error' });
    fixture.detectChanges();

    expect(pantalla.querySelector('[role="alert"]')?.textContent).toContain(
      'No se han podido cargar',
    );
    expect(pantalla.querySelector('table')).toBeNull();

    pantalla.querySelector('button')?.click();
    fixture.detectChanges();
    expect(pantalla.querySelector('[aria-live="polite"][aria-atomic="true"]')?.textContent).toContain('Cargando');
    http.expectOne(URL).flush({ masVendidos: [], menosVendidos: [] });
  });
});

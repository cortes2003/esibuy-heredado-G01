import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { signal } from '@angular/core';
import { Router, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { App } from '../../app';
import { AuthService, Usuario, Rol } from '../../core/auth.service';
import { CarritoService } from '../carrito.service';
import { AlertasService } from '../alertas.service';

const URL = 'http://localhost:8080/api/cliente/alertas';
const AVISO = {
  id: 'aviso',
  idProducto: 'producto',
  tipo: 'NUEVO_PRODUCTO',
  mensaje: 'Nuevo producto',
  fecha: '2026-11-23T10:00:00Z',
  leida: false,
};

describe('CP-NOT-03: indicador de alertas en la cabecera', () => {
  const usuario = signal<Usuario | null>(null);
  let http: HttpTestingController;
  let fixture: ReturnType<typeof TestBed.createComponent<App>>;
  let servicio: AlertasService;

  function cuenta(id: string, rol: Rol = 'CLIENTE'): Usuario {
    return { id, rol, nombre: 'Ana', email: 'ana@ejemplo.es' };
  }

  function actualizar() {
    fixture.detectChanges();
    TestBed.tick();
    fixture.detectChanges();
  }

  function boton(): HTMLButtonElement | null {
    return fixture.nativeElement.querySelector('app-indicador-alertas .campana');
  }

  beforeEach(() => {
    usuario.set(null);
    TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { usuario, logout: vi.fn() } },
        {
          provide: CarritoService,
          useValue: { numeroArticulos: signal(0), obtener: vi.fn(() => of({})) },
        },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    servicio = TestBed.inject(AlertasService);
    fixture = TestBed.createComponent(App);
  });

  afterEach(() => http.verify());

  it.each(['CLIENTE', 'PREMIUM'] as const)(
    'carga las alertas al entrar %s y muestra un contador accesible',
    (rol) => {
      usuario.set(cuenta('A', rol));
      actualizar();
      expect(boton()?.getAttribute('aria-label')).toContain('cargando');
      http.expectOne({ method: 'GET', url: URL }).flush({ alertas: [AVISO], noLeidas: 1 });
      actualizar();
      expect(boton()?.getAttribute('aria-label')).toBe('Notificaciones, 1 sin leer');
      expect(boton()?.textContent).toContain('1');
      boton()?.click();
      actualizar();
      expect(fixture.nativeElement.querySelector('#resumen-alertas').textContent).toContain(
        '1 notificación sin leer',
      );
      fixture.nativeElement.querySelector('[aria-label="Cerrar notificaciones"]').click();
      actualizar();
      expect(fixture.nativeElement.querySelector('#resumen-alertas')).toBeNull();
    },
  );

  it.each(['ADMIN', 'VENDEDOR', null] as const)(
    'no muestra el indicador ni consulta alertas para %s',
    (rol) => {
      usuario.set(rol ? cuenta('A', rol) : null);
      actualizar();
      expect(boton()).toBeNull();
      http.expectNone(URL);
    },
  );

  it('oculta el contador con cero y muestra el estado vacío', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [], noLeidas: 0 });
    actualizar();
    expect(fixture.nativeElement.querySelector('.contador')).toBeNull();
    boton()?.click();
    actualizar();
    expect(fixture.nativeElement.querySelector('#resumen-alertas').textContent).toContain(
      'No tienes notificaciones',
    );
  });

  it('permite reintentar cuando falla la carga sin presentar un contador antiguo', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush(null, { status: 503, statusText: 'Service Unavailable' });
    actualizar();
    expect(boton()?.getAttribute('aria-label')).toContain('no se han podido cargar');
    boton()?.click();
    actualizar();
    fixture.nativeElement.querySelector('#resumen-alertas [role="status"] button').click();
    actualizar();
    http.expectOne(URL).flush({ alertas: [AVISO], noLeidas: 3 });
    actualizar();
    expect(servicio.noLeidas()).toBe(3);
    expect(boton()?.getAttribute('aria-label')).toBe('Notificaciones, 3 sin leer');
  });

  it('limpia inmediatamente el contador al cerrar sesión y descarta peticiones de otra cuenta', () => {
    usuario.set(cuenta('A'));
    actualizar();
    const pendiente = http.expectOne(URL);
    usuario.set(cuenta('B'));
    actualizar();
    expect(pendiente.cancelled).toBe(true);
    http.expectOne(URL).flush({ alertas: [AVISO], noLeidas: 5 });
    actualizar();
    expect(servicio.noLeidas()).toBe(5);
    usuario.set(null);
    expect(servicio.noLeidas()).toBe(0);
    expect(servicio.alertas()).toEqual([]);
    actualizar();
    expect(boton()).toBeNull();
  });

  it('no vuelve a cargar por cambiar solo los datos públicos del mismo cliente', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [], noLeidas: 0 });
    actualizar();
    usuario.set({ ...cuenta('A'), nombre: 'Otro nombre' });
    actualizar();
    http.expectNone(URL);
  });

  it('muestra nuevas y leídas en el orden del servidor con fecha y enlace al producto', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({
      alertas: [
        AVISO,
        {
          ...AVISO,
          id: 'anterior',
          idProducto: 'otro',
          mensaje: 'Ha bajado de precio',
          fecha: '2026-11-22T10:00:00Z',
          leida: true,
        },
      ],
      noLeidas: 1,
    });
    actualizar();
    boton()?.click();
    actualizar();
    const filas: NodeListOf<HTMLLIElement> =
      fixture.nativeElement.querySelectorAll('.lista-alertas li');
    expect(filas).toHaveLength(2);
    expect(filas[0].classList.contains('nueva')).toBe(true);
    expect(filas[0].querySelector('.estado')?.textContent).toBe('Nueva');
    expect(filas[0].querySelector('.mensaje')?.textContent).toBe('Nuevo producto');
    expect(filas[0].querySelector('time')?.getAttribute('datetime')).toBe(AVISO.fecha);
    expect(filas[0].querySelector('time')?.textContent).toContain('23/11/2026');
    expect(filas[0].querySelector('a')?.getAttribute('href')).toBe('/cliente/productos/producto');
    expect(filas[1].classList.contains('nueva')).toBe(false);
    expect(filas[1].querySelector('.estado')?.textContent).toBe('Leída');
    expect(filas[1].querySelector('.mensaje')?.textContent).toBe('Ha bajado de precio');
    expect(filas[1].querySelector('a')?.getAttribute('href')).toBe('/cliente/productos/otro');
    http.expectNone(URL);
    expect(servicio.noLeidas()).toBe(1);
  });

  it('cierra al pulsar Escape y devuelve el foco a la campana', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [AVISO], noLeidas: 1 });
    actualizar();
    boton()?.click();
    actualizar();
    fixture.nativeElement.querySelector('[aria-label="Cerrar notificaciones"]').focus();
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    actualizar();
    expect(fixture.nativeElement.querySelector('#resumen-alertas')).toBeNull();
    expect(document.activeElement).toBe(boton());
  });

  it('cierra al abrir la ficha sin modificar el estado de lectura', () => {
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [AVISO], noLeidas: 1 });
    actualizar();
    boton()?.click();
    actualizar();
    fixture.nativeElement.querySelector('.lista-alertas a').click();
    actualizar();
    expect(navegar).toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('#resumen-alertas')).toBeNull();
    expect(servicio.alertas()[0].leida).toBe(false);
    expect(servicio.noLeidas()).toBe(1);
    http.expectNone(URL);
  });

  it('cierra con un clic fuera del cajón', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [], noLeidas: 0 });
    actualizar();
    boton()?.click();
    actualizar();
    document.body.click();
    actualizar();
    expect(fixture.nativeElement.querySelector('#resumen-alertas')).toBeNull();
  });
});

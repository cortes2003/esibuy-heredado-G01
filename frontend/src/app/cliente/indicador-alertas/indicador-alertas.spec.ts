import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Component, signal } from '@angular/core';
import { Router, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { App } from '../../app';
import { apiInterceptor } from '../../core/api.interceptor';
import { AuthService, Usuario, Rol } from '../../core/auth.service';
import { CarritoService } from '../carrito.service';
import { AlertasService } from '../alertas.service';

const URL = 'http://localhost:8080/api/cliente/alertas';
const AVISO = {
  id: 'aviso',
  idProducto: 'producto',
  tipo: 'NUEVO_PRODUCTO' as const,
  mensaje: 'Nuevo producto',
  fecha: '2026-11-23T10:00:00Z',
  leida: false,
};

@Component({ template: '<h1>Ficha del producto</h1>' })
class FichaProductoPrueba {}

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
        provideRouter([{ path: 'cliente/productos/:id', component: FichaProductoPrueba }]),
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
    fixture.nativeElement.querySelector('#resumen-alertas [aria-live="polite"][aria-atomic="true"] button').click();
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

  it('CP-NOT-05 muestra el producto y sus precios históricos con formato monetario', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({
      alertas: [
        {
          ...AVISO,
          id: 'bajada',
          idProducto: 'auriculares',
          tipo: 'BAJADA_PRECIO',
          mensaje: 'El producto Auriculares Bluetooth ha bajado de precio',
          leida: true,
          precioAnterior: 79.99,
          precioNuevo: 59.99,
        },
      ],
      noLeidas: 0,
    });
    actualizar();
    boton()?.click();
    actualizar();

    const fila: HTMLLIElement = fixture.nativeElement.querySelector('.lista-alertas li');
    const importes = Array.from(fila.querySelectorAll('.precios-historicos dd')).map((elemento) =>
      elemento.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(fila.querySelector('.tipo-alerta')?.textContent).toBe('Bajada de precio');
    expect(fila.querySelector('.mensaje')?.textContent).toBe(
      'El producto Auriculares Bluetooth ha bajado de precio',
    );
    expect(importes).toEqual(['79,99 €', '59,99 €']);
    expect(fila.querySelector('.estado')?.textContent).toBe('Leída');
    expect(fila.querySelector('a')?.getAttribute('href')).toBe('/cliente/productos/auriculares');
  });

  it('conserva alertas antiguas sin precios y no muestra importes en otros tipos', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({
      alertas: [
        {
          ...AVISO,
          id: 'bajada-antigua',
          tipo: 'BAJADA_PRECIO',
          mensaje: 'Aviso de bajada antiguo',
        },
        {
          ...AVISO,
          id: 'disponibilidad',
          tipo: 'DISPONIBILIDAD',
          mensaje: 'El producto vuelve a estar disponible',
          precioAnterior: 100,
          precioNuevo: 80,
        },
      ],
      noLeidas: 2,
    });
    actualizar();
    boton()?.click();
    actualizar();

    const filas: NodeListOf<HTMLLIElement> =
      fixture.nativeElement.querySelectorAll('.lista-alertas li');
    expect(filas).toHaveLength(2);
    expect(filas[0].querySelector('.mensaje')?.textContent).toBe('Aviso de bajada antiguo');
    expect(filas[0].querySelector('.precios-historicos')).toBeNull();
    expect(filas[1].querySelector('.mensaje')?.textContent).toBe('El producto vuelve a estar disponible');
    expect(filas[1].querySelector('.tipo-alerta')).toBeNull();
    expect(filas[1].querySelector('.precios-historicos')).toBeNull();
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

  it('navega a la ficha y cierra el cajón sin modificar el estado de lectura', async () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [AVISO], noLeidas: 1 });
    actualizar();
    boton()?.click();
    actualizar();
    fixture.nativeElement.querySelector('.lista-alertas a').click();
    await fixture.whenStable();
    actualizar();
    expect(TestBed.inject(Router).url).toBe('/cliente/productos/producto');
    expect(fixture.nativeElement.textContent).toContain('Ficha del producto');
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

  it('muestra la carga en el cajón y sustituye ese estado por la lista al recibir la respuesta', () => {
    usuario.set(cuenta('A'));
    actualizar();
    const peticion = http.expectOne(URL);
    boton()?.click();
    actualizar();
    const cajon = () => fixture.nativeElement.querySelector('#resumen-alertas');
    expect(cajon().getAttribute('aria-busy')).toBe('true');
    expect(cajon().textContent).toContain('Cargando notificaciones');
    expect(cajon().textContent).not.toContain('No tienes notificaciones');
    expect(cajon().querySelector('.lista-alertas')).toBeNull();
    peticion.flush({ alertas: [AVISO], noLeidas: 1 });
    actualizar();
    expect(cajon().getAttribute('aria-busy')).toBe('false');
    expect(cajon().querySelectorAll('.lista-alertas li')).toHaveLength(1);
    expect(cajon().textContent).not.toContain('Cargando notificaciones');
  });

  it('mantiene visibles los avisos leídos aunque el contador sea cero', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [{ ...AVISO, leida: true }], noLeidas: 0 });
    actualizar();
    expect(fixture.nativeElement.querySelector('.contador')).toBeNull();
    boton()?.click();
    actualizar();
    const cajon: HTMLElement = fixture.nativeElement.querySelector('#resumen-alertas');
    expect(cajon.textContent).toContain('Tienes todas las notificaciones leídas');
    expect(cajon.querySelectorAll('.lista-alertas li')).toHaveLength(1);
    expect(cajon.querySelector('.estado')?.textContent).toBe('Leída');
    expect(cajon.querySelector('.nueva')).toBeNull();
    expect(cajon.textContent).not.toContain('No tienes notificaciones');
  });

  it('abrevia visualmente el contador y conserva el número completo en la etiqueta accesible', () => {
    usuario.set(cuenta('A'));
    actualizar();
    const alertas = Array.from({ length: 100 }, (_, indice) => ({
      ...AVISO,
      id: `aviso-${indice}`,
    }));
    http.expectOne(URL).flush({ alertas, noLeidas: 100 });
    actualizar();
    expect(fixture.nativeElement.querySelector('.contador').textContent.trim()).toBe('99+');
    expect(boton()?.getAttribute('aria-label')).toBe('Notificaciones, 100 sin leer');
    boton()?.click();
    actualizar();
    expect(fixture.nativeElement.querySelectorAll('.lista-alertas li')).toHaveLength(100);
  });

  it('presenta los mensajes como texto sin interpretar contenido HTML', () => {
    usuario.set(cuenta('A'));
    actualizar();
    const mensaje = '<img src=x onerror="alert(1)"> Oferta <script>alert(1)</script>';
    http.expectOne(URL).flush({ alertas: [{ ...AVISO, mensaje }], noLeidas: 1 });
    actualizar();
    boton()?.click();
    actualizar();
    const texto: HTMLElement = fixture.nativeElement.querySelector('.lista-alertas .mensaje');
    expect(texto.textContent).toBe(mensaje);
    expect(texto.querySelector('img, script')).toBeNull();
  });

  it('conserva la lista y no repite la consulta al cerrar y reabrir el cajón', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [AVISO], noLeidas: 1 });
    actualizar();
    boton()?.click();
    actualizar();
    fixture.nativeElement.querySelector('[aria-label="Cerrar notificaciones"]').click();
    actualizar();
    boton()?.click();
    actualizar();
    expect(fixture.nativeElement.querySelector('.lista-alertas .mensaje').textContent).toBe(
      AVISO.mensaje,
    );
    expect(servicio.noLeidas()).toBe(1);
    expect(servicio.alertas()[0].leida).toBe(false);
    http.expectNone(URL);
  });

  it('relaciona el botón con el cajón abierto y permite cerrarlo recuperando el foco', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [AVISO], noLeidas: 1 });
    actualizar();
    expect(boton()?.getAttribute('aria-expanded')).toBe('false');
    expect(boton()?.hasAttribute('aria-controls')).toBe(false);
    boton()?.click();
    actualizar();
    expect(boton()?.getAttribute('aria-expanded')).toBe('true');
    const id = boton()?.getAttribute('aria-controls');
    const cajon = document.getElementById(id!);
    expect(cajon).not.toBeNull();
    expect(document.getElementById(cajon!.getAttribute('aria-labelledby')!)?.textContent).toBe(
      'Notificaciones',
    );
    const cerrar: HTMLButtonElement = cajon!.querySelector('[aria-label="Cerrar notificaciones"]')!;
    cerrar.focus();
    cerrar.click();
    actualizar();
    expect(document.activeElement).toBe(boton());
    expect(boton()?.getAttribute('aria-expanded')).toBe('false');
    expect(document.getElementById(id!)).toBeNull();
  });

  it('cierra al mover el foco fuera sin devolvérselo a la campana', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [AVISO], noLeidas: 1 });
    actualizar();
    boton()?.click();
    actualizar();
    const enlace: HTMLAnchorElement = fixture.nativeElement.querySelector('.lista-alertas a');
    enlace.focus();
    actualizar();
    expect(fixture.nativeElement.querySelector('#resumen-alertas')).not.toBeNull();
    const perfil: HTMLAnchorElement = fixture.nativeElement.querySelector(
      '.actions a[href="/perfil"]',
    );
    perfil.focus();
    actualizar();
    expect(fixture.nativeElement.querySelector('#resumen-alertas')).toBeNull();
    expect(document.activeElement).toBe(perfil);
  });

  it('retira el contenido de la cuenta anterior y cierra el cajón al cambiar de usuario', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [{ ...AVISO, mensaje: 'Privado de A' }], noLeidas: 1 });
    actualizar();
    boton()?.click();
    actualizar();
    expect(fixture.nativeElement.textContent).toContain('Privado de A');
    usuario.set(cuenta('B'));
    expect(servicio.alertas()).toEqual([]);
    expect(servicio.noLeidas()).toBe(0);
    actualizar();
    expect(fixture.nativeElement.textContent).not.toContain('Privado de A');
    expect(fixture.nativeElement.querySelector('#resumen-alertas')).toBeNull();
    expect(boton()?.getAttribute('aria-expanded')).toBe('false');
    http.expectOne(URL).flush({ alertas: [{ ...AVISO, mensaje: 'Privado de B' }], noLeidas: 1 });
    actualizar();
    boton()?.click();
    actualizar();
    expect(fixture.nativeElement.textContent).toContain('Privado de B');
    expect(fixture.nativeElement.textContent).not.toContain('Privado de A');
    usuario.set(null);
    actualizar();
    expect(fixture.nativeElement.textContent).not.toContain('Privado de B');
    expect(boton()).toBeNull();
  });

  it('cancela la carga y retira el indicador si la cuenta deja de tener rol de cliente', () => {
    usuario.set(cuenta('A'));
    actualizar();
    const pendiente = http.expectOne(URL);
    boton()?.click();
    actualizar();
    usuario.set(cuenta('A', 'VENDEDOR'));
    actualizar();
    expect(pendiente.cancelled).toBe(true);
    expect(servicio.alertas()).toEqual([]);
    expect(servicio.noLeidas()).toBe(0);
    expect(boton()).toBeNull();
    expect(fixture.nativeElement.querySelector('#resumen-alertas')).toBeNull();
  });

    
  it('HU-10: cancelar el borrado de leídas no envía DELETE', () => {
    usuario.set(cuenta('A'));
    actualizar();

    http.expectOne({ method: 'GET', url: URL }).flush({
      alertas: [{ ...AVISO, leida: true }],
      noLeidas: 0,
    });
    actualizar();

    boton()?.click();
    actualizar();

    const botones = Array.from(
      fixture.nativeElement.querySelectorAll(
        '#resumen-alertas button',
      ),
    ) as HTMLButtonElement[];

    const borrarLeidas = botones.find((b) =>
      b.textContent?.includes('Eliminar todas las leídas'),
    );

    expect(borrarLeidas).toBeTruthy();
    borrarLeidas!.click();
    actualizar();

    const dialogo = fixture.nativeElement.querySelector(
      'app-dialogo-confirmacion',
    ) as HTMLElement;

    expect(dialogo).not.toBeNull();

    const cancelar = Array.from(
      dialogo.querySelectorAll('button'),
    ).find((b) => /cancelar/i.test(b.textContent ?? ''));

    expect(cancelar).toBeTruthy();
    cancelar!.click();
    actualizar();

    expect(
      fixture.nativeElement.querySelector('app-dialogo-confirmacion'),
    ).toBeNull();

    http.expectNone({ method: 'DELETE', url: URL + '/leidas' });
  });

  it('HU-10: confirmar el borrado de leídas envía DELETE y recarga', () => {
    usuario.set(cuenta('A'));
    actualizar();

    http.expectOne({ method: 'GET', url: URL }).flush({
      alertas: [
        { ...AVISO, id: 'leida', leida: true },
        { ...AVISO, id: 'nueva', leida: false },
      ],
      noLeidas: 1,
    });
    actualizar();

    boton()?.click();
    actualizar();

    const botones = Array.from(
      fixture.nativeElement.querySelectorAll(
        '#resumen-alertas button',
      ),
    ) as HTMLButtonElement[];

    const borrarLeidas = botones.find((b) =>
      b.textContent?.includes('Eliminar todas las leídas'),
    );

    expect(borrarLeidas).toBeTruthy();
    borrarLeidas!.click();
    actualizar();

    const dialogo = fixture.nativeElement.querySelector(
      'app-dialogo-confirmacion',
    ) as HTMLElement;

    expect(dialogo).not.toBeNull();

    const confirmar = Array.from(
      dialogo.querySelectorAll('button'),
    ).find((b) => /eliminar/i.test(b.textContent ?? ''));

    expect(confirmar).toBeTruthy();
    confirmar!.click();
    actualizar();

    http.expectOne({
      method: 'DELETE',
      url: URL + '/leidas',
    }).flush(null);

    actualizar();

    http.expectOne({
      method: 'GET',
      url: URL,
    }).flush({
      alertas: [{ ...AVISO, id: 'nueva', leida: false }],
      noLeidas: 1,
    });

    actualizar();

    expect(
      fixture.nativeElement.querySelector('app-dialogo-confirmacion'),
    ).toBeNull();

    expect(
      fixture.nativeElement.querySelector('#resumen-alertas')?.textContent,
    ).not.toContain('Eliminar todas las leídas');
  }); 
});

describe('CP-NOT-04: marcar notificaciones como leídas', () => {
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
        provideRouter([{ path: 'cliente/productos/:id', component: FichaProductoPrueba }]),
        provideHttpClient(withInterceptors([apiInterceptor])),
        provideHttpClientTesting(),
        // El interceptor pide el token CSRF a AuthService en cada petición que modifica datos
        {
          provide: AuthService,
          useValue: {
            usuario,
            logout: vi.fn(),
            tokenCsrf: () => of({ headerName: 'X-CSRF-TOKEN', token: 'token-csrf-hu09' }),
            olvidarCsrf: vi.fn(),
            sesionCaducada: vi.fn(),
          },
        },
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

  afterEach(() => {
    http.verify();
  });

  it('marca una alerta individual como leída, la mantiene en la lista y oculta el contador si llega a cero', async () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [AVISO], noLeidas: 1 });
    actualizar();
    boton()?.click();
    actualizar();

    const fila = fixture.nativeElement.querySelector('.lista-alertas li');
    const enlace = fila.querySelector('a');
    const botonMarcar: HTMLButtonElement = fila.querySelector('button.marcar-leida');
    expect(botonMarcar).not.toBeNull();
    expect(botonMarcar.type).toBe('button');
    expect(botonMarcar.textContent?.trim()).toBe('Marcar como leída');
    expect(enlace.contains(botonMarcar)).toBe(false);

    botonMarcar.focus();
    botonMarcar.click();
    actualizar();

    const peticion = http.expectOne({ method: 'PATCH', url: `${URL}/aviso/leida` });
    peticion.flush({ alertas: [{ ...AVISO, leida: true }], noLeidas: 0 });
    actualizar();

    http.expectNone(URL);
    expect(servicio.noLeidas()).toBe(0);
    expect(fixture.nativeElement.querySelector('.contador')).toBeNull();
    expect(boton()?.getAttribute('aria-label')).toBe('Notificaciones, 0 sin leer');

    const filasActualizadas = fixture.nativeElement.querySelectorAll('.lista-alertas li');
    expect(filasActualizadas).toHaveLength(1);
    expect(filasActualizadas[0].classList.contains('nueva')).toBe(false);
    expect(filasActualizadas[0].querySelector('.estado')?.textContent).toBe('Leída');
    expect(filasActualizadas[0].querySelector('button.marcar-leida')).toBeNull();
    await Promise.resolve(); // el componente mueve el foco en una microtarea
    expect(document.activeElement).toBe(filasActualizadas[0].querySelector('a'));
  });

  it('marca todas las alertas como leídas con una única acción y actualiza el indicador y el foco', async () => {
    usuario.set(cuenta('A'));
    actualizar();
    const segunda = { ...AVISO, id: 'aviso-2', idProducto: 'prod-2', mensaje: 'Bajó de precio' };
    http.expectOne(URL).flush({ alertas: [AVISO, segunda], noLeidas: 2 });
    actualizar();
    boton()?.click();
    actualizar();

    const botonTodas: HTMLButtonElement = fixture.nativeElement.querySelector('button.marcar-todas');
    expect(botonTodas).not.toBeNull();
    expect(botonTodas.type).toBe('button');
    expect(botonTodas.textContent?.trim()).toBe('Marcar todas como leídas');

    botonTodas.focus();
    botonTodas.click();
    actualizar();

    const peticion = http.expectOne({ method: 'PATCH', url: `${URL}/leidas` });
    peticion.flush({
      alertas: [
        { ...AVISO, leida: true },
        { ...segunda, leida: true },
      ],
      noLeidas: 0,
    });
    actualizar();

    http.expectNone(URL);
    expect(servicio.noLeidas()).toBe(0);
    expect(fixture.nativeElement.querySelector('.contador')).toBeNull();
    expect(fixture.nativeElement.querySelector('button.marcar-todas')).toBeNull();
    expect(fixture.nativeElement.querySelectorAll('button.marcar-leida')).toHaveLength(0);
    expect(fixture.nativeElement.querySelectorAll('.lista-alertas li')).toHaveLength(2);
    expect(fixture.nativeElement.querySelector('#resumen-alertas').textContent).toContain(
      'Tienes todas las notificaciones leídas',
    );
    await Promise.resolve(); // el componente mueve el foco en una microtarea
    expect(document.activeElement).toBe(
      fixture.nativeElement.querySelector('[aria-label="Cerrar notificaciones"]'),
    );
  });

  it('no muestra acciones innecesarias ni repite PATCH en alertas ya leídas', () => {
    const leida = { ...AVISO, leida: true };
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [leida], noLeidas: 0 });
    actualizar();
    boton()?.click();
    actualizar();

    expect(fixture.nativeElement.querySelector('button.marcar-leida')).toBeNull();
    expect(fixture.nativeElement.querySelector('button.marcar-todas')).toBeNull();

    let completado = false;
    servicio.marcarComoLeida('aviso').subscribe({ next: () => (completado = true) });
    expect(completado).toBe(true);
    servicio.marcarTodasComoLeidas().subscribe({ next: () => (completado = true) });
    http.expectNone(`${URL}/aviso/leida`);
    http.expectNone(`${URL}/leidas`);
  });

  it('conserva la lista y muestra aviso si el servidor responde 404 al marcar una alerta', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [AVISO], noLeidas: 1 });
    actualizar();
    boton()?.click();
    actualizar();

    fixture.nativeElement.querySelector('button.marcar-leida').click();
    actualizar();
    http
      .expectOne({ method: 'PATCH', url: `${URL}/aviso/leida` })
      .flush(null, { status: 404, statusText: 'Not Found' });
    actualizar();

    expect(servicio.noLeidas()).toBe(1);
    expect(servicio.alertas()[0].leida).toBe(false);
    expect(fixture.nativeElement.querySelectorAll('.lista-alertas li')).toHaveLength(1);
    expect(fixture.nativeElement.querySelector('#resumen-alertas').textContent).toContain(
      'No se ha podido marcar la notificación como leída',
    );
  });

  it('mantiene el estado leído al cerrar sesión y volver a entrar y descarta respuestas de otra cuenta', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [AVISO], noLeidas: 1 });
    actualizar();
    boton()?.click();
    actualizar();

    fixture.nativeElement.querySelector('button.marcar-leida').click();
    actualizar();
    http
      .expectOne({ method: 'PATCH', url: `${URL}/aviso/leida` })
      .flush({ alertas: [{ ...AVISO, leida: true }], noLeidas: 0 });
    actualizar();

    usuario.set(null);
    actualizar();
    expect(servicio.alertas()).toEqual([]);

    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [{ ...AVISO, leida: true }], noLeidas: 0 });
    actualizar();
    expect(servicio.noLeidas()).toBe(0);
    expect(servicio.alertas()[0].leida).toBe(true);
    expect(fixture.nativeElement.querySelector('.contador')).toBeNull();
  });

  it('envía withCredentials y token CSRF en las peticiones PATCH de marcado', () => {
    usuario.set(cuenta('A'));
    actualizar();
    http.expectOne(URL).flush({ alertas: [AVISO], noLeidas: 1 });
    actualizar();
    boton()?.click();
    actualizar();

    fixture.nativeElement.querySelector('button.marcar-leida').click();
    actualizar();

    const peticion = http.expectOne({ method: 'PATCH', url: `${URL}/aviso/leida` });
    expect(peticion.request.withCredentials).toBe(true);
    expect(peticion.request.headers.get('X-CSRF-TOKEN')).toBe('token-csrf-hu09');
    peticion.flush({ alertas: [{ ...AVISO, leida: true }], noLeidas: 0 });
    actualizar();
  });
});
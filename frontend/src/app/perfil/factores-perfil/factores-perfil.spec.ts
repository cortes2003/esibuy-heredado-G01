import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';

import {
  DosFactoresApiService,
  ErrorDosFactores,
  EstadoFactores,
} from '../../seguridad/dos-factores-api.service';
import { FactoresPerfil } from './factores-perfil';

const CLIENTE_SIN_FACTORES: EstadoFactores = {
  dosFactoresActivo: false,
  tercerFactorActivo: false,
  dosFactoresObligatorio: false,
  tercerFactorObligatorio: false,
  puedeDesactivar: true,
};
const CLIENTE_CON_FACTORES: EstadoFactores = { ...CLIENTE_SIN_FACTORES, dosFactoresActivo: true, tercerFactorActivo: true };
const OBLIGATORIOS: EstadoFactores = {
  dosFactoresActivo: true,
  tercerFactorActivo: true,
  dosFactoresObligatorio: true,
  tercerFactorObligatorio: true,
  puedeDesactivar: false,
};

/**
 * HU-14, T14.5: la tarjeta «Seguridad de la cuenta» de Mi perfil. Casos CP-3FA-191 a CP-3FA-200. Un cliente ve los botones para
 * activar o desactivar el 2FA y el 3FA; un administrador o un vendedor ven su estado como obligatorio y NINGÚN botón.
 */
describe('FactoresPerfil', () => {
  const api = {
    factores: vi.fn(),
    desactivarDosFactores: vi.fn(),
    pedirCodigoTercerFactor: vi.fn(),
    activarTercerFactor: vi.fn(),
    desactivarTercerFactor: vi.fn(),
    reenviarCodigoTercerFactor: vi.fn(),
  };

  beforeEach(() => {
    for (const funcion of Object.values(api)) {
      funcion.mockReset();
    }
    TestBed.configureTestingModule({
      imports: [FactoresPerfil],
      providers: [provideRouter([]), { provide: DosFactoresApiService, useValue: api }],
    });
  });

  async function abrir(estado: EstadoFactores): Promise<{ fixture: ComponentFixture<FactoresPerfil>; html: HTMLElement }> {
    api.factores.mockResolvedValue(estado);
    const fixture = TestBed.createComponent(FactoresPerfil);
    await fixture.whenStable();
    fixture.detectChanges();
    return { fixture, html: fixture.nativeElement as HTMLElement };
  }

  const boton = (html: HTMLElement, id: string) => html.querySelector<HTMLElement>(`#${id}`);

  async function escribir(fixture: ComponentFixture<FactoresPerfil>, html: HTMLElement, nombre: string, valor: string) {
    const entrada = html.querySelector<HTMLInputElement>(`input[name="${nombre}"]`)!;
    entrada.value = valor;
    entrada.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  }

  async function enviar(fixture: ComponentFixture<FactoresPerfil>, html: HTMLElement) {
    html.querySelector<HTMLFormElement>('#formulario-factores')!.dispatchEvent(new Event('submit', { cancelable: true }));
    await fixture.whenStable();
    fixture.detectChanges();
  }

  it('un cliente sin factores ve su estado y los botones para activarlos', async () => { // CP-3FA-191
    const { html } = await abrir(CLIENTE_SIN_FACTORES);

    expect(html.querySelector('#estado-dos-factores')?.textContent).toContain('Desactivada');
    expect(html.querySelector('#estado-tercer-factor')?.textContent).toContain('Desactivado');
    expect(boton(html, 'activar-dos-factores')?.getAttribute('href')).toBe('/cuenta/seguridad');
    expect(boton(html, 'activar-tercer-factor')).not.toBeNull();
    expect(boton(html, 'desactivar-dos-factores')).toBeNull();
    expect(boton(html, 'desactivar-tercer-factor')).toBeNull();
    expect(html.querySelector('#aviso-obligatorios')).toBeNull();
  });

  it('un cliente con factores ve los botones para desactivarlos', async () => { // CP-3FA-192
    const { html } = await abrir(CLIENTE_CON_FACTORES);

    expect(html.querySelector('#estado-dos-factores')?.textContent).toContain('Activada');
    expect(boton(html, 'desactivar-dos-factores')).not.toBeNull();
    expect(boton(html, 'desactivar-tercer-factor')).not.toBeNull();
    expect(boton(html, 'activar-dos-factores')).toBeNull();
  });

  it('un administrador o un vendedor ve los factores como obligatorios y ningún botón', async () => { // CP-3FA-193
    const { html } = await abrir(OBLIGATORIOS);

    expect(html.querySelector('#estado-dos-factores')?.textContent).toContain('obligatoria');
    expect(html.querySelector('#estado-tercer-factor')?.textContent).toContain('obligatorio');
    expect(html.querySelectorAll('button, a.btn').length).toBe(0);
    expect(html.querySelector('#aviso-obligatorios')).not.toBeNull();
  });

  it('desactivar el 2FA pide contraseña y código, lo envía y vuelve a consultar el estado', async () => { // CP-3FA-194
    api.desactivarDosFactores.mockResolvedValue(undefined);
    const { fixture, html } = await abrir(CLIENTE_CON_FACTORES);
    api.factores.mockResolvedValue({ ...CLIENTE_CON_FACTORES, dosFactoresActivo: false });

    boton(html, 'desactivar-dos-factores')!.click();
    fixture.detectChanges();
    await fixture.whenStable(); // ngModel registra sus controles de forma asincrona
    fixture.detectChanges();
    await escribir(fixture, html, 'contrasena', 'Clave-De-Prueba-42!');
    await escribir(fixture, html, 'codigo', '123456');
    await enviar(fixture, html);

    expect(api.desactivarDosFactores).toHaveBeenCalledWith('Clave-De-Prueba-42!', '123456');
    expect(api.factores).toHaveBeenCalledTimes(2);
    expect(html.querySelector('#mensaje-factores')?.textContent).toContain('desactivado');
    expect(html.querySelector('#formulario-factores')).toBeNull();
    expect(html.querySelector('#estado-dos-factores')?.textContent).toContain('Desactivada');
  });

  it('activar el 3FA: contraseña, código al correo y código para confirmar', async () => { // CP-3FA-195
    api.pedirCodigoTercerFactor.mockResolvedValue(undefined);
    api.activarTercerFactor.mockResolvedValue(undefined);
    const { fixture, html } = await abrir(CLIENTE_SIN_FACTORES);
    api.factores.mockResolvedValue({ ...CLIENTE_SIN_FACTORES, tercerFactorActivo: true });

    boton(html, 'activar-tercer-factor')!.click();
    fixture.detectChanges();
    await fixture.whenStable(); // ngModel registra sus controles de forma asincrona
    fixture.detectChanges();
    expect(html.querySelector('input[name="codigo"]')).toBeNull();
    await escribir(fixture, html, 'contrasena', 'Clave-De-Prueba-42!');
    await enviar(fixture, html);

    expect(api.pedirCodigoTercerFactor).toHaveBeenCalledWith('Clave-De-Prueba-42!');
    expect(html.querySelector('input[name="contrasena"]')).toBeNull();
    expect(html.querySelector('input[name="codigo"]')).not.toBeNull();
    await fixture.whenStable();
    fixture.detectChanges();
    await escribir(fixture, html, 'codigo', '654321');
    await enviar(fixture, html);

    expect(api.activarTercerFactor).toHaveBeenCalledWith('654321');
    expect(html.querySelector('#mensaje-factores')?.textContent).toContain('activado');
    expect(html.querySelector('#estado-tercer-factor')?.textContent).toContain('Activado');
  });

  it('desactivar el 3FA sigue los mismos dos pasos', async () => { // CP-3FA-196
    api.pedirCodigoTercerFactor.mockResolvedValue(undefined);
    api.desactivarTercerFactor.mockResolvedValue(undefined);
    const { fixture, html } = await abrir(CLIENTE_CON_FACTORES);

    boton(html, 'desactivar-tercer-factor')!.click();
    fixture.detectChanges();
    await fixture.whenStable(); // ngModel registra sus controles de forma asincrona
    fixture.detectChanges();
    await escribir(fixture, html, 'contrasena', 'Clave-De-Prueba-42!');
    await enviar(fixture, html);
    await fixture.whenStable();
    fixture.detectChanges();
    await escribir(fixture, html, 'codigo', '654321');
    await enviar(fixture, html);

    expect(api.desactivarTercerFactor).toHaveBeenCalledWith('654321');
    expect(api.activarTercerFactor).not.toHaveBeenCalled();
  });

  it('una contraseña incorrecta se muestra junto al campo y no pasa al paso del código', async () => { // CP-3FA-197
    api.pedirCodigoTercerFactor.mockRejectedValue(
      new ErrorDosFactores('validacion', 'Revisa los datos introducidos.', { contrasena: ['CONTRASENA_INCORRECTA'] }),
    );
    const { fixture, html } = await abrir(CLIENTE_SIN_FACTORES);

    boton(html, 'activar-tercer-factor')!.click();
    fixture.detectChanges();
    await fixture.whenStable(); // ngModel registra sus controles de forma asincrona
    fixture.detectChanges();
    await escribir(fixture, html, 'contrasena', 'mala');
    await enviar(fixture, html);

    expect(html.querySelector('.error-campo')?.textContent).toContain('La contraseña no es correcta');
    expect(html.querySelector('input[name="codigo"]')).toBeNull();
    expect(api.activarTercerFactor).not.toHaveBeenCalled();
  });

  it('un código incorrecto mantiene el paso y se muestra junto al campo', async () => { // CP-3FA-198
    api.pedirCodigoTercerFactor.mockResolvedValue(undefined);
    api.activarTercerFactor.mockRejectedValue(
      new ErrorDosFactores('validacion', 'Revisa los datos introducidos.', { codigo: ['CODIGO_INCORRECTO'] }),
    );
    const { fixture, html } = await abrir(CLIENTE_SIN_FACTORES);

    boton(html, 'activar-tercer-factor')!.click();
    fixture.detectChanges();
    await fixture.whenStable(); // ngModel registra sus controles de forma asincrona
    fixture.detectChanges();
    await escribir(fixture, html, 'contrasena', 'Clave-De-Prueba-42!');
    await enviar(fixture, html);
    await escribir(fixture, html, 'codigo', '000000');
    await enviar(fixture, html);

    expect(html.querySelector('input[name="codigo"]')).not.toBeNull();
    expect(html.querySelector('.error-campo')?.textContent).toContain('El código no es correcto');
  });

  it('«enviar otro» pide un código nuevo y lo avisa; cancelar cierra el formulario sin llamar a nada más', async () => { // CP-3FA-199
    api.pedirCodigoTercerFactor.mockResolvedValue(undefined);
    api.reenviarCodigoTercerFactor.mockResolvedValue(undefined);
    const { fixture, html } = await abrir(CLIENTE_SIN_FACTORES);

    boton(html, 'activar-tercer-factor')!.click();
    fixture.detectChanges();
    await fixture.whenStable(); // ngModel registra sus controles de forma asincrona
    fixture.detectChanges();
    await escribir(fixture, html, 'contrasena', 'Clave-De-Prueba-42!');
    await enviar(fixture, html);
    const otro = Array.from(html.querySelectorAll<HTMLButtonElement>('button')).find((b) => b.textContent?.includes('enviar otro'))!;
    otro.click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(api.reenviarCodigoTercerFactor).toHaveBeenCalledTimes(1);
    expect(html.querySelector('#mensaje-factores')?.textContent).toContain('código nuevo');

    Array.from(html.querySelectorAll<HTMLButtonElement>('button')).find((b) => b.textContent?.includes('Cancelar'))!.click();
    fixture.detectChanges();
    expect(html.querySelector('#formulario-factores')).toBeNull();
    expect(api.activarTercerFactor).not.toHaveBeenCalled();
  });

  it('si no se puede consultar el estado, avisa y permite reintentar', async () => { // CP-3FA-200
    api.factores.mockRejectedValueOnce(new ErrorDosFactores('servidor', 'El servicio no está disponible en este momento.'));
    const fixture = TestBed.createComponent(FactoresPerfil);
    await fixture.whenStable();
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;

    expect(html.querySelector('.error-factores')?.textContent).toContain('no está disponible');
    api.factores.mockResolvedValue(CLIENTE_SIN_FACTORES);
    html.querySelector<HTMLButtonElement>('button')!.click();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(html.querySelector('#estado-dos-factores')).not.toBeNull();
  });
});

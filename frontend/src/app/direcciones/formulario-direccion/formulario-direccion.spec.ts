import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';

import { Direccion, DireccionService } from '../direccion.service';
import { FormularioDireccion } from './formulario-direccion';

const GUARDADA: Direccion = {
  id: '64b7f0c2a1b2c3d4e5f60777',
  destinatario: 'Ana López',
  calle: 'Calle Mayor',
  numero: '5',
  pisoPuerta: '2ºB',
  codigoPostal: '13001',
  ciudad: 'Ciudad Real',
  provincia: 'Ciudad Real',
  predeterminada: false,
};

/**
 * HU-15 T15.3 (CP-DIR-26 a CP-DIR-30). El formulario de dirección solo acepta datos válidos en cada campo, muestra el
 * error junto al campo con un mensaje claro y también los errores por campo que devuelve el servidor.
 */
describe('CP-DIR formulario de dirección', () => {
  let fixture: ComponentFixture<FormularioDireccion>;
  let servicio: {
    crear: ReturnType<typeof vi.fn>;
    modificar: ReturnType<typeof vi.fn>;
    obtener: ReturnType<typeof vi.fn>;
    marcarPredeterminada: ReturnType<typeof vi.fn>;
  };

  function montar(id: string | null = null): void {
    servicio = {
      crear: vi.fn(() => of(GUARDADA)),
      modificar: vi.fn(() => of(GUARDADA)),
      obtener: vi.fn(() => of(GUARDADA)),
      marcarPredeterminada: vi.fn(() => of(GUARDADA)),
    };
    TestBed.configureTestingModule({
      imports: [FormularioDireccion],
      providers: [
        provideRouter([]),
        { provide: DireccionService, useValue: servicio },
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { paramMap: { get: () => id }, queryParamMap: { get: () => null } } },
        },
      ],
    });
    vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    fixture = TestBed.createComponent(FormularioDireccion);
    fixture.detectChanges();
  }

  function escribir(campo: string, valor: string): void {
    const entrada = fixture.nativeElement.querySelector(`[formControlName="${campo}"]`) as HTMLInputElement;
    entrada.value = valor;
    entrada.dispatchEvent(new Event('input'));
    entrada.dispatchEvent(new Event('blur'));
    fixture.detectChanges();
  }

  function rellenarValido(): void {
    escribir('destinatario', 'Ana López');
    escribir('calle', 'Calle Mayor');
    escribir('numero', '5');
    escribir('codigoPostal', '13001');
    escribir('ciudad', 'Ciudad Real');
    escribir('provincia', 'Ciudad Real');
  }

  function texto(selector: string): string | null {
    return (fixture.nativeElement.querySelector(selector) as HTMLElement | null)?.textContent?.trim() ?? null;
  }

  function enviar(): void {
    (fixture.nativeElement.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('CP-DIR-26 una calle formada solo por números muestra el error junto al campo y no se envía', () => {
    montar();
    rellenarValido();
    escribir('calle', '223');
    expect(texto('#error-calle')).toBe('La calle no puede ser solo números: añade el nombre de la vía.');
    enviar();
    expect(servicio.crear).not.toHaveBeenCalled();
  });

  it('CP-DIR-27 una ciudad formada solo por números y un número con letras muestran su error', () => {
    montar();
    rellenarValido();
    escribir('ciudad', '232333');
    escribir('numero', 'mm');
    expect(texto('#error-ciudad')).toBe('La ciudad no puede ser solo números ni símbolos.');
    expect(texto('#error-numero')).toBe('El número solo puede contener cifras (hasta 5).');
    enviar();
    expect(servicio.crear).not.toHaveBeenCalled();
  });

  it('CP-DIR-28 caracteres peligrosos en la calle o el piso se rechazan con su mensaje', () => {
    montar();
    rellenarValido();
    escribir('calle', '<script>');
    escribir('pisoPuerta', '{x}');
    expect(texto('#error-calle')).toContain('solo puede llevar letras');
    expect(texto('#error-piso')).toContain('Piso y puerta solo pueden llevar');
    enviar();
    expect(servicio.crear).not.toHaveBeenCalled();
  });

  it('CP-DIR-29 una dirección válida se envía recortada y sin errores', () => {
    montar();
    rellenarValido();
    escribir('calle', '  Calle 2 de Mayo ');
    expect(fixture.nativeElement.querySelector('.error-campo')).toBeNull();
    enviar();
    expect(servicio.crear).toHaveBeenCalledTimes(1);
    expect(servicio.crear.mock.calls[0][0]).toMatchObject({ calle: 'Calle 2 de Mayo', numero: '5', pisoPuerta: null });
  });

  it('CP-DIR-30 los errores por campo del servidor salen junto al campo y se quitan al corregirlo', () => {
    montar();
    rellenarValido();
    servicio.crear.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 400,
            error: { errores: { calle: ['SIN_LETRAS'], numero: ['SOLO_NUMEROS'] } },
          }),
      ),
    );
    enviar();
    expect(texto('#error-calle')).toBe('La calle no puede ser solo números: añade el nombre de la vía.');
    expect(texto('#error-numero')).toBe('El número solo puede contener cifras (hasta 5).');
    escribir('calle', 'Calle Menor');
    expect(texto('#error-calle')).toBeNull();
    expect(texto('#error-numero')).not.toBeNull();
  });

  it('CP-DIR-30b editar una dirección existente carga sus datos válidos y valida los cambios', () => {
    montar(GUARDADA.id);
    expect(servicio.obtener).toHaveBeenCalledWith(GUARDADA.id);
    expect(fixture.nativeElement.querySelector('.error-campo')).toBeNull();
    escribir('numero', '5B');
    expect(texto('#error-numero')).toBe('El número solo puede contener cifras (hasta 5).');
    enviar();
    expect(servicio.modificar).not.toHaveBeenCalled();
    escribir('numero', '7');
    enviar();
    expect(servicio.modificar).toHaveBeenCalledTimes(1);
  });
});

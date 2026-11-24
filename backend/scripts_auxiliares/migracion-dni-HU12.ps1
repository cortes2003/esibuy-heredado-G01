# HU-12 - Migracion de DNI antiguos
# Por defecto solo muestra cuantos DNI estan pendientes.

param(
    [switch]$Aplicar
)

$argumentos = @(
    "--esibuy.dni.migrar=true"
)

if ($Aplicar) {
    $argumentos += "--esibuy.dni.simulacion=false"
} else {
    $argumentos += "--esibuy.dni.simulacion=true"
}

$argumentoSpring = $argumentos -join " "

.\mvnw.cmd spring-boot:run `
    "-Dspring-boot.run.arguments=$argumentoSpring"

# v1.3.0 — Language Update

Set `language: es` or `language: en` in config.yml and run `/psenchant reload`. Existing configurations without the key default to Spanish. Existing books and equipment retain their enchantments; hold each item and run `/psenchant refresh` to update its displayed language. IDs remain unchanged. Third-party saved rewards must be updated manually.

# PlasmaSpace Enchantments — Niveles I–V

Plugin experimental para Paper 1.21.11, Java 21. Incluye 16 habilidades con niveles I–V guardados en PDC. Los objetos de la versión anterior (IDs sin nivel) se interpretan como nivel I.

## Comandos

- `/psenchant list`
- `/psenchant give thor 3` — libro Thor III
- `/psenchant apply mineria 5` — aplica Minería V al objeto en mano
- `/psenchant give thor 5 NombreJugador`
- `/psenchant reload`

Permiso: `plasmaspaceenchants.admin` (OP).

## Yunque

Coloca un objeto compatible a la izquierda y un libro personalizado a la derecha. El resultado hereda el nivel más alto. Dos niveles iguales suben un nivel (III + III = IV), hasta V. También se admite combinar objetos iguales con PDC. La implementación utiliza `PrepareAnvilEvent`; requiere probar consumo/coste con Paper en servidor antes de producción.

## Progresión

- Minería: Prisa I–V.
- Enganche: mayor experiencia por captura (I–V).
- Guardia: 1–5 creepers.
- Invisibilidad: aumenta la probabilidad y duración.
- Estallido: Fuerza I–V; resistencia al fuego constante.
- Destructor: aumenta radio y daño.
- Shadow: aumenta duración de invisibilidad y margen de activación.
- Alma: probabilidad de conservar objeto 20/40/60/80/100%; **a diferencia de la versión anterior, niveles I–IV no garantizan retención**.
- Batman: visión nocturna de mayor duración.
- Velocidad: Velocidad I–V.
- Thor: aumenta probabilidad.
- Decapitación: aumenta probabilidad.
- Caída: reduce altura mínima para anular daño.
- Hemorragia: aumenta probabilidad y duración.
- Reflector: aumenta probabilidad.
- Replantador: aumenta probabilidad de no consumir semillas (requiere al menos una semilla).

Probabilidades se calculan multiplicando la probabilidad base por el nivel, con máximo 100%. Cooldowns de ataques se reducen un 12% por nivel adicional. Ajusta valores en `config.yml`.

## GitHub Actions

Crea `.github/workflows/build.yml` (incluido en este ZIP), haz commit y abre **Actions → Build Plugin → Run workflow**. Descarga el artifact `PlasmaSpaceEnchantments-JAR` al finalizar. No se ha ejecutado aquí una compilación real contra Paper 1.21.11.

## Advertencias

La pesca automática aún entrega bacalao simplificado; la retención de Alma aún no persiste ante reinicios entre muerte y respawn. Comprueba compatibilidad con otros plugins de yunques y protección de regiones.

### Destructor de Mundos: sonido reforzado

Al activarse reproduce una explosión más fuerte para jugadores a 64 bloques o menos. Ajusta `settings.worldbreaker-sound-radius`, `settings.worldbreaker-sound-volume` y `settings.worldbreaker-sound-pitch` en `config.yml`. El sonido no modifica bloques.

## v1.1.2 - Sonido Destructor de Mundos
El efecto reproduce el rugido del Ender Dragon (`ENTITY_ENDER_DRAGON_GROWL`) en lugar de la explosión genérica. El radio, volumen y tono se configuran en `config.yml`.

## 1.2.0 Christmas & Winter Expansion
13 nuevos IDs: ventisca, muneco, santa, corazon, artica, glacial, navidad, cometa, pisada, cascabeles, chocolate, beso, aura. Sin Regalo Sorpresa. Todos admiten niveles I–V y el sistema de yunque existente. Ejemplo: `/psenchant give ventisca 5`. La congelación de jugadores limita desplazamiento horizontal; en mobs aplica lentitud intensa. Tormenta Ártica afecta al objetivo y monstruos cercanos. El guardián es un gólem de nieve vanilla temporal. Pisada y aura son partículas, no bloques. Desactivar individualmente con winter.<id>.enabled: false. Añadir la sección winter del config nuevo al config existente si se desea editar sus valores. Conservar copia de seguridad. Compilar con Actions > Build Plugin. No se ha verificado en servidor.

## 1.2.1 — Enchantment Lore
Los 29 libros muestran descripción, objetos compatibles y nivel máximo. El lore se reconstruye al combinar libros. `/psenchant refresh` actualiza un libro antiguo sostenido en la mano (administradores). Los libros personalizados regeneran su lore completo; los equipos conservan el formato anterior. No cambia la lógica de habilidades.

## v1.2.2 — Plugin Information Update

- `/psenchant info`, `/psce info` o `/psenchant` muestran información del plugin.
- `plasmaspaceenchants.info` (todos por defecto) permite consultar información.
- Los comandos administrativos conservan `plasmaspaceenchants.admin` (OP por defecto).
- Autocompletado según permisos; la consola puede consultar información y ejecutar give/apply indicando jugador.
- No se modifica la lógica de encantamientos ni su almacenamiento PDC.

## v1.2.3 — Book Lore Design

Espacios entre secciones, objetos compatibles en una línea independiente y eliminación del título duplicado en libros individuales. Los libros combinados conservan los títulos de cada encantamiento. Actualiza libros existentes con `/psenchant refresh`. Sin cambios en habilidades ni PDC.


## v1.4.0 — Six New Enchantments (development)

Adds six IDs: `permanencia`, `toxicidad`, `suerte_minera`, `reparadora`, `smelter`, and `telekinesis`. All support levels I–V and Spanish/English book descriptions.

- **Permanencia Abyssal**: chance to prevent item durability damage, scaling from 20% to 100%.
- **Toxicidad**: independent chance to inflict Poison and Hunger on hit; does not replace Hemorragia.
- **Suerte Minera**: chance of extra XP from blocks that naturally drop XP.
- **Reparadora**: chance to prevent armor durability damage.
- **Smelter**: smelts common ore/material drops (including raw metals, ores, ancient debris, sand and cobblestone).
- **Telekinesis**: sends mined block drops to the player's inventory; overflow drops at the player's location. Smelter and Telekinesis can be combined.

Compatibility: Permanencia applies to durable items; Reparadora applies to armor and elytra; Toxicidad to melee weapons; the three mining enchantments to pickaxes. Test on a Paper 1.21.11 server before production. This is a development build and has not yet been verified by a completed CI run.

### Extractor de encantamientos

El objeto de un solo uso se entrega con `/psenchant extractor [jugador]`. Sostén el objeto encantado en la mano secundaria y el extractor en la principal; haz clic derecho para abrir el menú y seleccionar el encantamiento que deseas retirar. El encantamiento seleccionado se entrega en un libro y los demás permanecen en el objeto. Es compatible con encantamientos personalizados y encantamientos vanilla.

# 📝 Historial de Cambios (Changelog) - TiviPro

## 🚀 Versión 2.2

### 📺 Mejora en Televisión en Directo
- **Reproducción Continua e Ininterrumpida**: Reutilización de la instancia de ExoPlayer/Media3 entre la ventana pequeña de previsualización y la pantalla completa.
- **Transición Fluida**: Al salir de pantalla completa, el canal continúa reproduciéndose inmediatamente con imagen y sonido en la vista previa, sin recargar el stream.
- **Navegación por Mando (D-Pad)**: Restauración inteligente del foco del mando a distancia en el canal activo al salir de pantalla completa en Android TV y Fire TV.
- **Gestión Eficiente del Ciclo de Vida**: Liberación completa del reproductor al salir de la sección de Televisión en directo, evitando reproducciones en segundo plano.

### 🎭 Búsqueda Avanzada por Actores en Cine y Series
- **Búsqueda por Reparto Real**: Los buscadores de Películas y Series permiten encontrar contenido escribiendo el nombre de los actores del reparto (ej. «Tom Hanks» o «Penélope Cruz»).
- **Normalización Inteligente**: Coincidencia insensible a acentos, mayúsculas y orden de las palabras («penelope cruz» encuentra «Penélope Cruz» y viceversa).
- **Índice Local Persistente**: Guardado local automático del reparto para que las búsquedas futuras sean instantáneas y sin necesidad de red.
- **Consultas a TMDB**: Búsqueda en segundo plano de créditos en TMDB para emparejar por ID o título y año cuando el catálogo aún no tenga el reparto enriquecido.
- **Etiquetado Visual**: Las tarjetas que aparecen por coincidencia de actor muestran la etiqueta informativa «con <Nombre del Actor>».

### ☁️ Servicios Online y Google Drive
- **Pestaña Servicios Online**: Renombrada la pestaña de Ajustes para agrupar las utilidades de nube y sincronización.
- **Copia de Seguridad en la Nube**: Guarda y restaura tus ajustes, canales favoritos y configuración personal en Google Drive.
- **Enlace Táctil Interactivo**: Botón azul directo para abrir la URL de autorización de Google Drive en el navegador web desde dispositivos táctiles.

### ⚙️ Rediseño de Ajustes y Trakt.tv
- **Botón Único de Vinculación Trakt**: Unificado el acceso a la sincronización con Trakt.tv en un único botón interactivo.
- **Acceso por QR y Enlace**: La ventana emergente muestra tanto el código QR como el enlace directo para abrir en navegador.
- **Gestión Limpia de Telegram**: Corrección en la desvinculación para limpiar la ID tanto en local como en la base de datos del servidor.

---

## 🚀 Versión 2.1

### 🎬 Sincronización con Trakt.tv
- Vinculación fácil escaneando el código QR con el móvil o introduciendo el código en la TV.
- Sincronización de películas, series e historial de vistos entre Trakt.tv y TiviPro.
- Scrobbling y actualización del historial al reproducir o marcar elementos como vistos.
- Botón "Sincronizar ahora" en Ajustes para actualizar la lista bajo demanda.

### 👁️ Gestión de Contenido Visto
- Insignias informativas de estado en las portadas de series y películas.
- Botón para ocultar elementos ya vistos en las pantallas de Cine y Series.
- Opción para marcar/desmarcar vistos por serie completa, temporada o episodio.

### 🔑 Teclado Virtual en TV
- Apertura del teclado bajo demanda únicamente al pulsar OK/Centro o hacer clic en la casilla.

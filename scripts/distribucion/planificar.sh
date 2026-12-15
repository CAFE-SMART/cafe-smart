#!/usr/bin/env bash
# Decide si hay que publicar un APK nuevo y calcula su versión.
#
# Distingue tres conjuntos de cambios del APK:
#   - actuales:   los de esta integración (ANTES..CABEZA).
#   - acumulados: todo lo que cambió desde la última release.
#   - pendientes: commits de primer padre desde la release que cambian el APK,
#                 sin [sin-apk] y posteriores a la llegada de este sistema.
# Un push publica solo si la integración actual cambia el APK y hay pendientes.
# No modifica archivos: la versión se entrega a Gradle con -PcafeSmartVersionCode
# y -PcafeSmartVersionName.
#
# Entradas (variables de entorno):
#   EVENTO       push o workflow_dispatch.
#   RAMA         rama evaluada (github.ref_name). Solo main puede publicar.
#   INCREMENTO   parche, menor o mayor. Solo cuenta en la ejecución manual.
#   MENSAJE      mensaje del commit. En un push admite [sin-apk],
#                [version:menor] y [version:mayor].
#   CABEZA       commit a evaluar (por defecto HEAD).
#   ANTES        commit anterior al push (github.event.before).
#   PUNTA        punta actual de main. Si falta y RAMA es main, se lee de GitHub.
#   REPO         owner/repo para consultar GitHub con gh.
#   ULTIMA_ETIQUETA, ULTIMO_NOMBRE, ULTIMO_CODIGO
#                datos de la última release. Si faltan, se leen de GitHub.
# Salida: líneas clave=valor en GITHUB_OUTPUT (y en la salida estándar).
set -euo pipefail

SCRIPT=scripts/distribucion/planificar.sh

# Lo que forma el APK. Pruebas, documentación, página web y workflows no cuentan.
RUTAS_APK=(
  app gradle build.gradle.kts settings.gradle.kts gradle.properties gradlew gradlew.bat
  ':(exclude,glob)app/src/test/**'
  ':(exclude,glob)app/src/androidTest/**'
  ':(exclude,glob)**/*.md'
  ':(exclude)app/google-services.json.example'
)

siguiente_version() { # nombre incremento
  local nombre=$1 incremento=$2
  [[ $nombre =~ ^([0-9]+)\.([0-9]+)(\.([0-9]+))?$ ]] || { echo "Versión no válida: $nombre" >&2; return 1; }
  local mayor=$((10#${BASH_REMATCH[1]})) menor=$((10#${BASH_REMATCH[2]})) parche=$((10#${BASH_REMATCH[4]:-0}))
  case $incremento in
    parche) echo "$mayor.$menor.$((parche + 1))" ;;
    menor) echo "$mayor.$((menor + 1))" ;;
    mayor) echo "$((mayor + 1)).0" ;;
    *) echo "Incremento no válido: $incremento" >&2; return 1 ;;
  esac
}

archivos_apk() { # desde hasta
  git diff --name-only "$1" "$2" -- "${RUTAS_APK[@]}"
}

# Clasifica un commit de primer padre: arranque, omitido, apk o nada.
clase_commit() { # commit
  local c=$1 padre
  padre=$(git rev-parse -q --verify "$c^1") || { echo arranque; return; }
  if ! git cat-file -e "$padre:$SCRIPT" 2>/dev/null; then
    echo arranque   # el sistema aún no existía: nunca se publica solo
  elif git log -1 --format=%B "$c" | grep -qF '[sin-apk]'; then
    echo omitido
  elif [[ -n $(archivos_apk "$padre" "$c") ]]; then
    echo apk
  else
    echo nada
  fi
}

commits_apk() { # desde hasta  -> commits de primer padre con clase apk
  local c
  for c in $(git rev-list --first-parent --reverse "$1..$2"); do
    [[ $(clase_commit "$c") == apk ]] && echo "$c"
  done
  return 0
}

etiqueta_existe() { # etiqueta
  git rev-parse -q --verify "refs/tags/$1" >/dev/null && return 0
  [[ -n ${REPO:-} ]] && gh api "repos/$REPO/git/ref/tags/$1" >/dev/null 2>&1 && return 0
  return 1
}

es_commit() { [[ -n ${1:-} && ! $1 =~ ^0+$ ]] && git cat-file -e "$1^{commit}" 2>/dev/null; }

salida() {
  if [[ -n ${GITHUB_OUTPUT:-} ]]; then printf '%s=%s\n' "$1" "$2" >> "$GITHUB_OUTPUT"; fi
  printf '%s=%s\n' "$1" "$2"
}

principal() {
  local evento=${EVENTO:-push} rama=${RAMA:-main} mensaje=${MENSAJE:-} incremento=parche
  local cabeza
  cabeza=$(git rev-parse --verify "${CABEZA:-HEAD}^{commit}")
  if [[ $evento == workflow_dispatch ]]; then
    incremento=${INCREMENTO:-parche}
  elif [[ $mensaje == *'[version:mayor]'* ]]; then
    incremento=mayor
  elif [[ $mensaje == *'[version:menor]'* ]]; then
    incremento=menor
  fi

  local etiqueta=${ULTIMA_ETIQUETA:-} nombre=${ULTIMO_NOMBRE:-} codigo=${ULTIMO_CODIGO:-}
  if [[ -z $etiqueta ]]; then
    etiqueta=$(gh api "repos/$REPO/releases/latest" --jq .tag_name)
    local datos
    datos=$(gh release download "$etiqueta" --repo "$REPO" -p version.json -O -)
    nombre=$(sed -n 's/.*"versionName" *: *"\([^"]*\)".*/\1/p' <<< "$datos")
    codigo=$(sed -n 's/.*"versionCode" *: *\([0-9][0-9]*\).*/\1/p' <<< "$datos")
  fi
  [[ $etiqueta == "v$nombre" ]] || { echo "La release $etiqueta no coincide con version.json ($nombre)" >&2; return 1; }
  [[ $codigo =~ ^[0-9]+$ ]] || { echo "versionCode no válido: $codigo" >&2; return 1; }

  local base
  base=$(git rev-list -n 1 "refs/tags/$etiqueta" 2>/dev/null) || { echo "No encuentro la etiqueta $etiqueta en el historial" >&2; return 1; }

  local nuevo_nombre nuevo_codigo=$((10#$codigo + 1))
  nuevo_nombre=$(siguiente_version "$nombre" "$incremento")

  # Cambios de la integración actual. Sin "antes" válido, se usa el primer padre.
  local antes=${ANTES:-}
  if [[ $evento == push ]] && ! es_commit "$antes"; then
    antes=$(git rev-parse -q --verify "$cabeza^1" || true)
  fi
  local actuales="" acumulados="" pendientes="" posteriores=""
  if [[ $evento == push && -n $antes ]]; then actuales=$(archivos_apk "$antes" "$cabeza"); fi

  local publicar=false motivo="" historial_ok=true
  if ! git merge-base --is-ancestor "$base" "$cabeza"; then
    historial_ok=false
    motivo="El commit no contiene la release $etiqueta (es anterior o de otro historial)."
  else
    acumulados=$(archivos_apk "$base" "$cabeza")
    pendientes=$(commits_apk "$base" "$cabeza")
  fi

  # En main, una integración más reciente con cambios del APK publicará por esta.
  local punta=${PUNTA:-}
  if [[ $historial_ok == true && $rama == main ]]; then
    if [[ -z $punta && -n ${REPO:-} ]]; then
      punta=$(gh api "repos/$REPO/git/ref/heads/main" --jq .object.sha)
    fi
    if [[ -n $punta && $punta != "$cabeza" ]]; then
      if ! es_commit "$punta"; then
        historial_ok=false; motivo="No encuentro la punta de main ($punta) en el historial."
      elif ! git merge-base --is-ancestor "$cabeza" "$punta"; then
        historial_ok=false; motivo="El commit ya no está en main."
      else
        posteriores=$(commits_apk "$cabeza" "$punta")
      fi
    fi
  fi

  if [[ $historial_ok != true ]]; then
    :
  elif [[ $rama != main ]]; then
    motivo="Rama $rama: nunca publica."
  elif [[ -n $posteriores ]]; then
    motivo="Hay una integración más reciente en main con cambios del APK; esa ejecución publicará."
  elif [[ $evento == push ]]; then
    if [[ $mensaje == *'[sin-apk]'* ]]; then
      motivo="La integración pide no publicar ([sin-apk])."
    elif [[ -z $actuales ]]; then
      motivo="Esta integración no cambia el APK."
    elif [[ -z $pendientes ]]; then
      motivo="Nada pendiente desde $etiqueta: ya publicado, arranque del sistema o [sin-apk]."
    else
      publicar=true
      motivo="Cambios del APK pendientes desde $etiqueta: $(wc -l <<< "$pendientes") integración(es)."
    fi
  else
    if [[ $incremento != parche ]]; then
      publicar=true; motivo="Publicación manual de versión $incremento."
    elif [[ -n $acumulados ]]; then
      publicar=true; motivo="Publicación manual de los cambios acumulados desde $etiqueta."
    else
      motivo="Sin cambios en el APK desde $etiqueta."
    fi
  fi

  if [[ $publicar == true ]] && etiqueta_existe "v$nuevo_nombre"; then
    echo "La etiqueta v$nuevo_nombre ya existe; no se sobrescribe." >&2
    return 1
  fi

  salida publicar "$publicar"
  salida motivo "$motivo"
  salida anterior "$etiqueta"
  salida base "$base"
  salida cabeza "$cabeza"
  salida etiqueta "v$nuevo_nombre"
  salida nombre "$nuevo_nombre"
  salida codigo "$nuevo_codigo"
  salida actuales "$(grep -c . <<< "$actuales" || true)"
  salida acumulados "$(grep -c . <<< "$acumulados" || true)"
  salida pendientes "$(grep -c . <<< "$pendientes" || true)"
}

if [[ ${BASH_SOURCE[0]} == "$0" ]]; then
  principal
fi

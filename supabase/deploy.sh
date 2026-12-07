#!/bin/sh
# Builds the shared Kotlin rules for JS and deploys the bingoal Edge Function.
#   ./supabase/deploy.sh            prod: the Bingoal project, used by the prod apps
#   ./supabase/deploy.sh staging    the Bingoal-staging project, used by the dev and staging apps
# Needs `supabase login` once, or SUPABASE_ACCESS_TOKEN set to a scoped access token.
set -e
cd "$(dirname "$0")/.."
case "${1:-prod}" in
  prod) ref=yqeewryluvjarjqfvmkx ;;
  staging) ref=uzgedfiuezgognfefszs ;;
  *) echo "usage: $0 [prod|staging]" >&2; exit 1 ;;
esac
./gradlew :core:syncEdgeCore -q
supabase functions deploy bingoal --remote=$ref --no-verify-jwt --use-api --yes

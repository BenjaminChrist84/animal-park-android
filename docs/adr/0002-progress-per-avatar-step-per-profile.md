# 0002. Progress per avatar, difficulty step per profile

_Adopted from the web app (animal-park). File paths in this record refer to the web code; on Android the same rule lives in `:core:data` and `:core:domain`._

Status: accepted

## Context
A profile can switch its avatar. So the question is whether collected stars and medals stay with the child or belong to the chosen avatar. The wish is that a new avatar gives a child a reason to earn everything again.

## Decision
**Stars and medals belong to the pair of profile and avatar.** With a new avatar, a child starts at 0 stars. If it switches back to an earlier avatar, that avatar's stars and medals are there again.

**The difficulty step belongs to the profile**, one per animal. It shows what the child can do, and that does not change with the avatar.

We turned down:
- All progress per profile. Then there would be no reason to keep playing with another avatar.
- The difficulty step per avatar as well. Then a child would have to solve the easiest tasks again with every new avatar.

## Consequences
Switching avatars becomes a new goal without making the child bored. Storage needs two separate parts: the difficulty step by profile and animal, and the stars by profile, avatar and animal. At first glance a child may be surprised that the stars are "gone". The interface should say so when the avatar is switched.

## Addendum: opening stands counts all avatars

Challenge mode (see GLOSSARY.md) opens stands with stars. For that, **the stars of all the profile's avatars count together**, although stars and medals themselves stay per avatar. Otherwise a new avatar would close most stands again, and a young child would not understand why the island shrank. How many stands are open is computed from the stars every time (two plus one per two stars), never stored, so no stand closes again, not even when grown-ups switch challenge mode off and on in the parent area. On Android the only stored part is the setting per profile (`profiles.challenge_mode`, database version 4; profiles from before have it on, like the web's profiles without the setting); the rule is `Stands` in `:core:domain`.

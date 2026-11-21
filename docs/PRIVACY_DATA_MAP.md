# StarNook — Privacy & Data Map (Phase 7)

Every piece of data handled by StarNook Release 1, where it lives, and how it is deleted:

| Data Category | Examples | Storage Location | Leaves Device? | User Control |
|---|---|---|---|---|
| **Profile & Preferences** | Display name, handle, bio, home city, favorite categories, theme | `DataStore` (`starnook_prefs`) | Never (unless user triggers Share/JSON Export) | Editable in Profile/Settings; wiped via **Delete All Personal Data** |
| **Places Catalog** | Bundled OSM Morocco places + User-added custom places | `Room` (`places` table) | Never | Custom places wiped via **Delete All Personal Data** |
| **Personal Tracking** | Want to Try bookmarks, Visits, Personal Scores, Favorite Dishes, Tags, **Private Notes** | `Room` (`saved_places`, `visits`) | Never (unless user shares or exports JSON) | Editable/deletable individually or wiped completely |
| **User Photos** | Visit photos & profile avatar | App-private `filesDir/photos/*.jpg` (compressed) | Never | Removable per visit; wiped completely on Delete All Data |
| **Collections** | Custom lists & memberships | `Room` (`collections`, `collection_memberships`) | Only if user taps Share Collection | Editable/deletable individually or wiped completely |
| **Approximate Location** | Network/passive last-known coordinates on user tap | In-memory only (not persisted) | Never sent to StarNook servers | Strictly optional `ACCESS_COARSE_LOCATION` runtime prompt |
| **Map Vector Tiles** | Tile style/vector requests for MapLibre | Network call to `tiles.openfreemap.org` | Standard HTTPS tile request (IP/User-Agent) when viewing Map tab | User can use Discover/Lists/Search without opening Map |

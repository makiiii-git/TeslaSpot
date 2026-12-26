package io.github.makiiii_git.teslaspot

import io.github.makiiii_git.tsunaguruma.CarPresenceService

/*
 * v0.6.0 までと同じ名前のサービス。中身は共通のコードのまま。
 *
 * Android は、ユーザー補助の ON/OFF や車の接続監視をサービスの名前で覚えている。
 * 名前が変わると、上書きアップデートのときにユーザー補助が OFF になってしまうため、
 * GitHub 版では変えない。
 */
class HotspotAccessibilityService : io.github.makiiii_git.tsunaguruma.HotspotAccessibilityService()

class TeslaPresenceService : CarPresenceService()

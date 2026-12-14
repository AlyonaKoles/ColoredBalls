package ru.alyona.circles

import android.app.Activity
import android.os.Bundle

class MainActivity : Activity() {
    private lateinit var game: GameView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = 0xff202439.toInt()
        window.navigationBarColor = 0xff202439.toInt()
        game = GameView(this, savedInstanceState?.getBundle("round"))
        setContentView(game)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBundle("round", game.saveRound())
    }
}

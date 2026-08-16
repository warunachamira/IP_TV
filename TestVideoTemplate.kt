import androidx.car.app.model.Template
import androidx.car.app.CarContext
import androidx.car.app.Screen

class TestVideoTemplate(carContext: CarContext) : Screen(carContext) {
    override fun onGetTemplate(): Template {
        return androidx.car.app.media.VideoTemplate.Builder().build()
    }
}

package controllers

import jakarta.inject.Inject
import play.api.mvc._

class Application @Inject() (cc: ControllerComponents) extends AbstractController(cc) {

  def index() = Action {
    Ok(views.html.index("Hello from Play 3 Scala"))
  }

}
